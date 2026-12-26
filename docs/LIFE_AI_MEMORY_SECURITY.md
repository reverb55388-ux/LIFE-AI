# LIFE AI — ARIA: Memory Security Implementation (Phase 09)

## 1. Encryption at Rest (`MemoryCipher.kt`)
- **Algorithm**: `AES/GCM/NoPadding`, 256-bit key, randomized IV per encryption (`setRandomizedEncryptionRequired(true)`), 128-bit authentication tag.
- **Ciphertext envelope**: `enc:v1:<base64_iv>:<base64_ciphertext>`.
- **Key storage**: `AndroidKeystoreMemoryCipher` stores the AES key inside `AndroidKeyStore` under alias `life_ai_memory_aes_v1`.
- **Database flag**: Every `MemoryEntity` row records `isEncrypted` honestly so the UI and backup status card report the real count of encrypted rows (`encryptedCount / totalMemories`).

### Honest Fallback Behavior
If `AndroidKeyStore` is unavailable (for example, in a JVM/Robolectric test sandbox or an unusual device keystore failure), `AndroidKeystoreMemoryCipher`:
- Does **not** pretend hardware encryption is active.
- Sets `isHardwareProtected = false`.
- Reports scheme name `"Device-local (Keystore unavailable)"`.
- On a real Android device supporting `AndroidKeyStore` (such as Samsung Galaxy A54, Android 13+), it reports `"Android Keystore (AES-256-GCM)"` and `isHardwareProtected = true`.
- If an encrypted row (`enc:v1:...`) cannot be decrypted (e.g., key unavailable or tampered ciphertext), `decrypt(...)` fails safely with a clear status placeholder (`"[Encrypted memory — Keystore unavailable]"`, `"[Corrupted encrypted memory]"`, or `"[Unable to decrypt memory record]"`) rather than crashing.

## 2. Duplicate Detection Without Plaintext Exposure
`MemoryHasher.sha256Hex(title, content)` normalizes whitespace and casing and stores a SHA-256 digest in `memories.contentHash`. Duplicate detection queries this indexed hash column instead of keeping a plaintext duplicate column in SQLite.

## 3. Input Validation & Safe Import
- `MemoryBackupCodec.previewImport(...)` enforces `app == "LIFE_AI_MEMORY"`, caps title length (`120` chars) and content length (`2,000` chars), caps custom category `id` (`64`) and `name` (`60`), skips malformed/empty entries (`invalidCount`), runs `MemoryPrivacyGuard.inspect(...)` on every imported record (`blockedSensitiveCount`), and never silently overwrites existing memories.
- `MemoryPrivacyGuard` runs on manual saves, chat/voice save proposals, edits, and imports.

## 4. App & Permission Security Verification
Inspected from the freshly compiled `app/build/outputs/apk/debug/app-debug.apk`:
- `READ_CALL_LOG`: **Absent**
- Broad storage permissions (`READ_EXTERNAL_STORAGE`, `WRITE_EXTERNAL_STORAGE`, `READ_MEDIA_*`, `MANAGE_EXTERNAL_STORAGE`): **Absent**
- `android.hardware.telephony`: Declared `android:required="false"` in `AndroidManifest.xml` (resolved Phase 08 lint error).
- `google-services.json`: Present and aligned with `com.aistudio.lifeai.kxrqvn` and debug SHA-1 `54f3dcbbece2c90c6c5dcc0e6a52bd71720d2be9`.
- Signing: V2 debug signer verified with `apksigner`.

## 5. Threat Model Boundaries & Honest Notes
- **User-exported backups (`life_ai_memories.json`)** are intentionally readable JSON (decrypted on export) so users can inspect, transfer, and back up their own memories across devices. Users should store exported backup files securely.
- **Physical device Keystore verification** (e.g., Samsung Galaxy A54 StrongBox/TEE behavior) cannot be run inside this cloud build container without a device or emulator.
