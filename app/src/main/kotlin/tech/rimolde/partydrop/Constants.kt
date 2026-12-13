package tech.rimolde.partydrop

/** Every URL, repo, default and file name the app uses, in one place. */
object Constants {
    const val API_BASE = "https://api.github.com"
    const val COPYPARTY_REPO = "9001/copyparty"
    const val COPYPARTY_ASSET = "copyparty-sfx.py"
    const val APP_REPO = "rimoldetech/partydrop-droid"
    const val APP_REPO_URL = "https://github.com/rimoldetech/partydrop-droid"
    const val SCRIPTS_REPO_URL = "https://github.com/rimoldetech/partydrop"
    const val COPYPARTY_URL = "https://github.com/9001/copyparty"
    const val COPYPARTY_ADVISORIES_URL = "https://github.com/9001/copyparty/security/advisories"
    const val CHAQUOPY_URL = "https://chaquo.com/chaquopy/"
    const val CLOUDFLARE_TERMS_URL = "https://www.cloudflare.com/website-terms/"
    const val DONT_KILL_MY_APP_URL = "https://dontkillmyapp.com/"

    const val TERMS_NOTICE =
        "The tunnel is a Cloudflare quick tunnel. Starting one means agreeing to Cloudflare's terms: " +
            CLOUDFLARE_TERMS_URL

    const val DEFAULT_PORT = 3923
    const val MIN_PORT = 1024
    const val MAX_PORT = 65535
    const val SUGGESTED_FOLDER = "partydrop"

    /** How long to wait for cloudflared to register before giving up on the tunnel. */
    const val TUNNEL_WAIT_SECONDS = 30
    /** How long Stop waits for copyparty before ending the server process. */
    const val STOP_WAIT_SECONDS = 10
    /** copyparty's exit code when its version has a security advisory. */
    const val ADVISORY_EXIT_CODE = 112

    /** The app's own folder inside its private storage, like the scripts' pdd/. */
    const val DATA_DIR = "pdd"
    const val SFX_FILE = "copyparty-sfx.py"
    const val VERSIONS_FILE = "versions.txt"
    const val CONFIG_FILE = "copyparty.conf"
    const val CUSTOM_FILE = "custom.conf"
    const val LOGIN_FILE = "login.txt"
    const val STATE_FILE = "state.json"
    const val LOG_FILE = "server.log"
    const val CLOUDFLARED_CONFIG_FILE = "cloudflared.yml"
    const val CONFIG_TEMPLATE_ASSET = "copyparty.conf.in"
    const val CUSTOM_TEMPLATE_ASSET = "custom.conf.in"
    const val CLOUDFLARED_LIB = "libcloudflared.so"

    const val NOTIFICATION_CHANNEL = "server"
    const val NOTIFICATION_ID = 1
    const val LOG_LINES_SHOWN = 5000
}
