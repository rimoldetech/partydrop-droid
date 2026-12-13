package tech.rimolde.partydrop.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import tech.rimolde.partydrop.BuildConfig
import tech.rimolde.partydrop.Constants

/** Versions, credits, licenses and trademarks, the same wording as the README. */
@Composable
fun AboutScreen(copypartyVersion: String?, pythonVersion: String?, openUrl: (String) -> Unit) {
    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("partydrop ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.titleLarge)
        Text("copyparty: ${copypartyVersion ?: "not downloaded yet"}")
        Text("cloudflared: ${BuildConfig.CLOUDFLARED_VERSION}")
        Text("Python: ${pythonVersion ?: "shown after the first start"}")

        Heading("Credits and licenses")
        Body(
            "partydrop for Android is MIT licensed. It's an independent project, not affiliated with, endorsed by " +
                "or sponsored by Google, Cloudflare, Inc. or the copyparty project.",
        )
        Body(
            "copyparty is made by 9001 (ed) and released under the MIT license. Every file-sharing feature here is " +
                "copyparty's work; partydrop downloads it unmodified from copyparty's releases and sets it up.",
        )
        Body(
            "cloudflared is Cloudflare's software, released under the Apache 2.0 license. This app ships a build of " +
                "Cloudflare's unmodified source, made for Android.",
        )
        Body("Python runs in the app through Chaquopy, MIT licensed. Pillow and mutagen are included for thumbnails and audio tags.")
        Body("QR codes are made with ZXing, Apache 2.0.")

        Heading("Trademarks")
        Body(
            "Android and Google are trademarks of Google LLC. Cloudflare and Cloudflare Tunnel are trademarks or " +
                "registered trademarks of Cloudflare, Inc.",
        )
        Body(Constants.TERMS_NOTICE)

        Heading("Links")
        Link("partydrop for Android on GitHub", Constants.APP_REPO_URL, openUrl)
        Link("partydrop scripts on GitHub", Constants.SCRIPTS_REPO_URL, openUrl)
        Link("copyparty", Constants.COPYPARTY_URL, openUrl)
        Link("Chaquopy", Constants.CHAQUOPY_URL, openUrl)
        Link("Cloudflare's terms", Constants.CLOUDFLARE_TERMS_URL, openUrl)
        Link("Phones that stop background apps: dontkillmyapp.com", Constants.DONT_KILL_MY_APP_URL, openUrl)
    }
}

@Composable
private fun Heading(text: String) {
    Text(text, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
}

@Composable
private fun Body(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium)
}

@Composable
private fun Link(label: String, url: String, openUrl: (String) -> Unit) {
    TextButton(onClick = { openUrl(url) }) { Text(label) }
}
