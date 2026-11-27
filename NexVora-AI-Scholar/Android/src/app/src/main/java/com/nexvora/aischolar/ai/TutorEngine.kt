package com.nexvora.aischolar.ai

import android.content.Context
import android.graphics.Bitmap
import com.google.ai.edge.gallery.data.BuiltInTaskId
import com.google.ai.edge.gallery.data.Model
import com.google.ai.edge.gallery.data.Task
import com.google.ai.edge.gallery.runtime.runtimeHelper
import com.google.ai.edge.gallery.ui.modelmanager.ModelManagerViewModel
import com.google.ai.edge.litertlm.Contents
import com.nexvora.aischolar.data.ScholarPrefs
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

class NoModelException : Exception("No AI model is installed and selected. Open Model Center to download one.")

class EngineException(message: String) : Exception(message)

enum class EnginePhase { IDLE, LOADING, GENERATING }

/**
 * Thin, honest wrapper over the existing on-device runtime. It never fabricates output: every
 * string it returns was produced by the selected LiteRT-LM model through the original runtime
 * helper, or an exception is thrown.
 */
@Singleton
class TutorEngine @Inject constructor(
  @ApplicationContext private val ctx: Context,
  private val prefs: ScholarPrefs,
) {
  private val _phase = MutableStateFlow(EnginePhase.IDLE)
  val phase: StateFlow<EnginePhase> = _phase.asStateFlow()

  /** modelName -> task id the model instance was last initialised for (text vs vision). */
  private val loadedFor = ConcurrentHashMap<String, String>()

  @Volatile private var runningModel: Model? = null

  fun textTask(mvm: ModelManagerViewModel): Task? = mvm.getTaskById(BuiltInTaskId.LLM_CHAT)

  fun visionTask(mvm: ModelManagerViewModel): Task? = mvm.getTaskById(BuiltInTaskId.LLM_ASK_IMAGE)

  /** Downloaded models usable for study chat. */
  fun installedModels(mvm: ModelManagerViewModel): List<Model> =
    textTask(mvm)?.models?.filter { mvm.isModelDownloaded(it) }.orEmpty()

  /** The model selected by the user. Falls back to the only installed model, never to a guess. */
  suspend fun activeModel(mvm: ModelManagerViewModel, task: Task? = textTask(mvm)): Model? {
    task ?: return null
    val installed = task.models.filter { mvm.isModelDownloaded(it) }
    val wanted = prefs.activeModel.first()
    return installed.firstOrNull { it.name == wanted } ?: installed.singleOrNull()
  }

  fun stop() {
    runningModel?.let { m -> runCatching { m.runtimeHelper.stopResponse(m) } }
  }

  /** Frees the model's memory. The model stays installed on disk. */
  fun unload(mvm: ModelManagerViewModel) {
    val task = textTask(mvm) ?: return
    for (m in task.models) {
      if (m.instance != null) {
        mvm.cleanupModel(context = ctx, task = task, model = m)
        loadedFor.remove(m.name)
      }
    }
  }

  private suspend fun ensureLoaded(mvm: ModelManagerViewModel, task: Task, model: Model) {
    val sameTask = loadedFor[model.name] == task.id
    if (model.initStatusFlow.value is Model.InitializationStatus.Initialized && sameTask) return

    if (model.initializing) {
      model.initStatusFlow.first { it !is Model.InitializationStatus.Initializing }
      if (model.initStatusFlow.value is Model.InitializationStatus.Initialized && loadedFor[model.name] == task.id) return
    }
    _phase.value = EnginePhase.LOADING
    val result = CompletableDeferred<String?>()
    val needsForce = model.initStatusFlow.value is Model.InitializationStatus.Initialized && !sameTask
    mvm.initializeModel(
      context = ctx,
      task = task,
      model = model,
      force = needsForce,
      onDone = { result.complete(null) },
      onError = { result.complete(it.ifBlank { "unknown error" }) },
    )
    val error = try { withTimeout(LOAD_TIMEOUT_MS) { result.await() } } catch (e: Exception) { "Model loading timed out. The device may not have enough memory for this model." }
    if (error != null) {
      _phase.value = EnginePhase.IDLE
      throw EngineException("Could not load the model: $error")
    }
    loadedFor[model.name] = task.id
  }

  /**
   * Runs one generation and streams the accumulated text to [onPartial]. Cancelling the calling
   * coroutine stops generation.
   */
  suspend fun generate(
    mvm: ModelManagerViewModel,
    system: String,
    prompt: String,
    images: List<Bitmap> = emptyList(),
    onPartial: (String) -> Unit = {},
  ): String {
    val task = (if (images.isNotEmpty()) visionTask(mvm) else textTask(mvm)) ?: throw EngineException("This build has no model task for the requested feature.")
    val model = activeModel(mvm, task) ?: throw NoModelException()
    if (images.isNotEmpty() && !task.isVisionEnabled(model)) {
      throw EngineException("The selected model cannot read images. Install a vision-capable model (marked 'Image') in Model Center.")
    }
    try {
      ensureLoaded(mvm, task, model)
      _phase.value = EnginePhase.GENERATING
      withContext(Dispatchers.Default) {
        model.runtimeHelper.resetConversation(
          model = model,
          supportImage = task.isVisionEnabled(model),
          supportAudio = false,
          systemInstruction = Contents.of(system),
        )
        delay(300)
      }
      runningModel = model
      return suspendCancellableCoroutine { cont ->
        val sb = StringBuilder()
        cont.invokeOnCancellation { runCatching { model.runtimeHelper.stopResponse(model) } }
        model.runtimeHelper.runInference(
          model = model,
          input = prompt,
          resultListener = { partial, done, _ ->
            sb.append(partial)
            onPartial(sb.toString())
            if (done && cont.isActive) cont.resume(sb.toString().trim())
          },
          cleanUpListener = {},
          onError = { msg -> if (cont.isActive) cont.resumeWithException(EngineException(msg)) },
          images = images,
        )
      }
    } finally {
      runningModel = null
      _phase.value = EnginePhase.IDLE
    }
  }

  private companion object {
    const val LOAD_TIMEOUT_MS = 5 * 60 * 1000L
  }
}
