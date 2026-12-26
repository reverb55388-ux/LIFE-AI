# LIFE AI — ARIA: Memory Privacy Model (Phase 09)

## 1. Core Privacy Principles
- **Explicit Consent Only**: ARIA never automatically stores every chat message or voice transcript. Commands such as "remember that..." produce a user-facing confirmation card before persistence.
- **On-Device Storage**: Memories live locally in `life_ai_offline.db` and are excluded from Firestore sync.
- **Master Kill Switch**: Turning `memoryEnabled` OFF in the Memory Dashboard or Settings immediately stops retrieval and prevents any saved fact from being added to AI prompts.
- **Minimal Exposure**: Only up to 5 relevant saved facts matching the active query are included in a cloud AI prompt—never the full memory store.
- **Zero Broad Storage Permissions**: Backup/restore uses Android Storage Access Framework (`CreateDocument` / `OpenDocument`), so the app does not request `READ_EXTERNAL_STORAGE`, `READ_MEDIA_IMAGES`, or `MANAGE_EXTERNAL_STORAGE`.

## 2. Hard-Blocked Data (`MemoryPrivacyGuard.kt`)
`MemoryPrivacyGuard.inspect(title, content)` evaluates text in English, Bengali, and Arabic and blocks saving or importing:
1. **API keys, tokens & private keys**: e.g. `AIza...`, `sk-...`, `ghp_...`, `BEGIN ... PRIVATE KEY`, `api_key=...`, `Bearer ...`
2. **Passwords & passcodes**: `password`, `passwd`, `passcode`, `pwd`, `secret code`, `পাসওয়ার্ড`, `পাসওয়ার্ড`, `كلمة المرور` / `كلمة السر`
3. **OTP, 2FA, PIN & CVV codes**: `otp`, `2fa`, `one-time password`, `verification code`, `auth code`, `pin code`, `atm pin`, `cvv`, `cvc`, `ওটিপি`, `পিন কোড`, `যাচাইকরণ কোড`, `رمز التحقق`, `رمز المرور`
4. **Banking secrets & payment cards**: `iban`, `routing number`, `swift code`, `bank account number`, `bkash pin`, `nagad pin`, `rocket pin`, `বিকাশ পিন`, `নগদ পিন`, `ব্যাংক অ্যাকাউন্ট নম্বর`, `رقم الحساب البنكي`, plus any 13–19 digit number passing the **Luhn check**.

## 3. Sensitive Personal Details (Explicit Consent Required)
Entries that are not credentials but contain sensitive categories are allowed **only after explicit user confirmation** via a consent checkbox in the editor dialog or inline suggestion card:
- **Health**: diagnoses, diabetes, cancer, blood group, medication, allergy, mental health, doctor/hospital/prescription (`bn`/`en`/`ar` patterns)
- **Government ID**: passport, national ID, NID, SSN, driving licence, birth certificate (`bn`/`en`/`ar` patterns)
- **Address/Contact**: email addresses, phone numbers, home address (`bn`/`en`/`ar` patterns)
- **Financial**: salary, income, debt, loan, tax ID, TIN number (`bn`/`en`/`ar` patterns)

## 4. Cloud Processing Disclosure & Sanitization
- The Memory Dashboard displays a clear cloud-processing notice informing the user that when Personal Memory is ON, only relevant snippets may be sent to the cloud AI provider to answer a question.
- Before any memory snippet enters `LifeAiAssistant.streamReply(...)`, `MemoryPrivacyGuard.sanitizeForCloudPrompt(...)` redacts accidentally matched API keys/tokens as `[REDACTED_KEY]` and Luhn-valid card numbers as `[REDACTED_CARD]`.

## 5. Limitations
Regex and Luhn scanning cannot guarantee detection of every obfuscated or paraphrased secret (for example, a password spelled out in words without a label). Users remain responsible for reviewing memories before approving save or export actions.
