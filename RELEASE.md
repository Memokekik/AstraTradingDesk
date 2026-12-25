# IRIS 1.3.0 release

## Verification
- Run `gradle --no-daemon testDebugUnitTest`.
- Build the debug verification APK with `gradle --no-daemon assembleDebug`.
- The release workflow produces a signed APK only when all four Actions secrets below are configured.

## Private signing configuration
Create these repository Actions secrets under **Settings -> Secrets and variables -> Actions**:

- `ASTRA_RELEASE_KEYSTORE_BASE64`: base64-encoded private JKS keystore.
- `ASTRA_RELEASE_STORE_PASSWORD`: keystore password.
- `ASTRA_RELEASE_KEY_ALIAS`: signing key alias.
- `ASTRA_RELEASE_KEY_PASSWORD`: signing key password.

Never commit the keystore or passwords to the repository. Keep an offline backup of the keystore and passwords; the same signing identity is required for future in-place app updates.

After configuring the secrets, run **Actions -> IRIS 1.3.0 Release** on branch `release/iris-1.3.0`. The signed artifact is named `iris-1.3.0-release-signed`.

## Safety
The release retains the existing demo-only trading behavior. It does not submit real exchange orders. API-provider keys remain user-entered and encrypted on-device with Android Keystore.
