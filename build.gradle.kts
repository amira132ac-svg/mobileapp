// Top-level build file where you can add configuration options common to all sub-projects/modules.
import java.util.Base64

plugins {
  alias(libs.plugins.android.application) apply false
  alias(libs.plugins.kotlin.compose) apply false
  // alias(libs.plugins.google.devtools.ksp) apply false
  alias(libs.plugins.secrets) apply false
}

// Ensure debug.keystore is always present in CI (e.g., GitHub Actions) before :app:validateSigningDebug runs.
val debugKeystoreFile = rootProject.file("debug.keystore")
if (!debugKeystoreFile.exists()) {
  val base64File = rootProject.file("debug.keystore.base64")
  if (base64File.exists()) {
    val cleanBase64 = base64File.readText().replace("\\s".toRegex(), "")
    debugKeystoreFile.writeBytes(Base64.getDecoder().decode(cleanBase64))
  } else {
    ProcessBuilder(
      "keytool", "-genkeypair", "-v",
      "-keystore", debugKeystoreFile.absolutePath,
      "-storepass", "android",
      "-alias", "androiddebugkey",
      "-keypass", "android",
      "-keyalg", "RSA",
      "-keysize", "2048",
      "-validity", "10000",
      "-dname", "CN=Android Debug,O=Android,C=US"
    ).inheritIO().start().waitFor()
  }
}
