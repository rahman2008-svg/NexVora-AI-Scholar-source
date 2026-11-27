# Model compatibility

**Runtime:** LiteRT-LM (on-device). Model files are `.litertlm` (and legacy `.task`) downloaded through the existing download manager.
**Catalogue:** the app fetches `model_allowlists/1_0_23.json` from the public allowlist host the first time (then caches it on disk). Only models in that catalogue marked for *AI Chat* appear in Model Center. NexVora does not add or invent any model URL.

Models present in the bundled copy `model_allowlists/1_0_23.json` (chat-capable, with catalogue size / minimum RAM as published there):

| Model | Size | Min RAM | Notes |
|---|---|---|---|
| Gemma-4-E2B-it | ~2.6 GB | 8 GB | |
| Gemma-4-E4B-it | ~3.7 GB | 12 GB | |
| Gemma-3n-E2B-it | ~3.7 GB | 8 GB | image input |
| Gemma-3n-E4B-it | ~4.9 GB | 12 GB | image input |
| Gemma3-1B-IT (int4) | ~0.58 GB | 6 GB | smallest option |
| Qwen2.5-1.5B-Instruct (q8) | ~1.6 GB | 6 GB | no login needed (not a gated repo, to be confirmed on device) |
| DeepSeek-R1-Distill-Qwen-1.5B | ~1.8 GB | 6 GB | reasoning style, verbose |

The app shows the live catalogue values, which may differ. Phi and other families are **not** listed because they are not in the catalogue for this runtime.

- **Gated models** (Gemma family) require accepting the licence on Hugging Face and signing in. Sign-in needs a Hugging Face OAuth app configured in `app/build.gradle.kts` (`appAuthRedirectScheme` is still a placeholder). Until configured, gated downloads fail with an access error; non-gated models are unaffected.
- **Bangla:** language quality was **not verified**. Test models yourself.
- **Vision:** only models flagged as image-capable can answer image questions.
- Please respect each model's licence (Gemma terms, Qwen licence, etc.).
