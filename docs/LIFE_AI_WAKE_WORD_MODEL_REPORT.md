# LIFE AI — ARIA: Bengali Wake Word Model & Engine Report (Phase 07)

## 1. Library & Approach Evaluation (Bengali `"আরিয়া!"`)

| Option | License | Built-in Bengali? | Offline? | Android Footprint | Assessment |
| --- | --- | --- | --- | --- | --- |
| **Phase 07 Shipped: Local PCM VAD + On-Demand `SpeechRecognizer`** | Android OS API (Free) | Uses device speech pack (`bn-BD`) | Depends on installed offline speech pack | ~0 KB extra APK size | Honest, zero-cost, compiles cleanly, **NOT** an ultra-low-power neural DSP wake chip. |
| **Picovoice Porcupine** | Commercial / Proprietary (~$6,000+/yr custom) | **No** self-service Bengali (custom contract only) | Yes (`.ppn` + `.pv`) | Small | Rejected for free-first project due to proprietary AccessKey & paid Bengali contract. |
| **openWakeWord** | Apache 2.0 | **No** (English embeddings/heads out of box) | Yes (ONNX / TFLite) | Small (<250 KB head + embeddings) | Requires collecting Bengali dataset + negative mining + custom ONNX training pipeline. |
| **Vosk** | Apache 2.0 | Yes (full ASR models) | Yes | Medium–Large (40MB+ models) | Continuous full-vocab decoding uses higher CPU/RAM/battery than dedicated KWS. |
| **sherpa-onnx (Recommended Next Upgrade)** | Apache 2.0 | Yes (Kaldi / Zipformer streaming Bengali acoustic models) | Yes (quantized `int8` ONNX) | ~15–45 MB model + native AAR | **Best free open-source path** for a true offline Bengali keyword spotter in a future release. |

## 2. Honest Disclosure About Phase 07

LIFE AI does **not** pretend that standard Android `SpeechRecognizer` is a true always-on low-power DSP wake-word engine, and it does **not** ship fabricated ML weights or dynamically download `.so` native libraries (which violates Google Play Dynamic Code Loading policy).

Phase 07 uses:
1. Local 16 kHz Mono PCM16 energy Voice Activity Detection (`AudioRecord` inside `AriaVoiceService`).
2. Short-window on-demand `SpeechRecognizer` verification **only** after 3 consecutive loud speech frames exceed the user's sensitivity threshold (`800` to `2,400` avg abs amplitude).
3. `WakeWordMatcher` Unicode NFC normalization + Bengali pronunciation variants (`আরিয়া`, `আরিয়া`, `আরিআ`, `আরীয়া`, `আরেয়া`, `হে আরিয়া`, `হ্যালো আরিয়া`, `শোনো আরিয়া`) + English/Arabic transliterations + false-positive blacklist (`area`, `malaria`, `various`, `scenario`, `maria`, etc.) + `6,000 ms` cooldown.

## 3. Requirements for Custom Bengali Offline Wake-Word Model (Future Upgrade)

To upgrade from `LOCAL_VAD_SPEECH_VERIFIER` to true offline neural KWS (`sherpa-onnx` or custom TFLite/ONNX):
1. **Model Selection:** Quantized (`int8`) `sherpa-onnx` streaming Zipformer Bengali KWS model + hotword token entry for `"আরিয়া"`.
2. **Dataset (if training custom openWakeWord / TFLite head):**
   - Positive samples: 500–2,000 diverse recordings of `"আরিয়া!"` / `"হে আরিয়া"` across male/female speakers, ages, Bangladeshi & West Bengal accents, distances (0.3m–2m), and ambient noise (fan, street, TV).
   - Negative samples: Bengali conversational speech, music, TV, and confusable words (e.g., `"এরিয়া"`, `"আসিয়া"`, `"মারিয়া"`).
3. **Bundling & Policy:** Bundle the verified `.onnx` / `.tflite` model statically in `app/src/main/assets/` (or Play Asset Delivery) with zero runtime code download, update `WakeWordEngineType` to include the KWS engine, and benchmark CPU/RAM/battery directly on Samsung Galaxy A54.
