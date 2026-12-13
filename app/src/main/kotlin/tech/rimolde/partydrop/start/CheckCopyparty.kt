package tech.rimolde.partydrop.start

import tech.rimolde.partydrop.Constants
import tech.rimolde.partydrop.core.DigestCheck
import tech.rimolde.partydrop.core.ReleaseCheck
import tech.rimolde.partydrop.net.GitHub
import tech.rimolde.partydrop.storage.AppFiles
import tech.rimolde.partydrop.storage.LogFile
import java.io.File

/** Makes sure the latest copyparty is downloaded, as the scripts do on each launch. */
class CheckCopyparty(private val files: AppFiles, private val log: LogFile) {
    /** Returns null when copyparty is ready, or why it isn't. */
    fun run(offline: Boolean): String? {
        val have = files.sfx.isFile
        if (offline) {
            log.info("Offline: not checking for a newer copyparty.")
            return if (have) null else "copyparty isn't downloaded yet. Turn Offline off for the first start."
        }
        val latest = try {
            GitHub.latestRelease(Constants.COPYPARTY_REPO)
        } catch (e: Exception) {
            log.warn("Could not check for a newer copyparty: ${e.message}")
            return if (have) null else "Could not download copyparty: ${e.message}"
        }
        if (!ReleaseCheck.copypartyNeedsDownload(files.copypartyTag(), have, latest)) {
            log.info("copyparty ${latest.tag} is up to date.")
            return null
        }
        val asset = latest.asset(Constants.COPYPARTY_ASSET)
            ?: return problem(have, "copyparty ${latest.tag} has no ${Constants.COPYPARTY_ASSET}.")
        log.info("Downloading copyparty ${latest.tag}...")
        val tmp = File(files.pdd, Constants.SFX_FILE + ".new")
        try {
            GitHub.download(asset.url, tmp)
        } catch (e: Exception) {
            tmp.delete()
            return problem(have, "Could not download copyparty: ${e.message}")
        }
        if (!DigestCheck.matches(tmp, asset.digest)) {
            tmp.delete()
            return problem(have, "copyparty's download didn't match GitHub's SHA256, so it wasn't used.")
        }
        if (!tmp.renameTo(files.sfx)) {
            tmp.delete()
            return problem(have, "Could not save copyparty.")
        }
        files.setCopypartyTag(latest.tag)
        log.ok("copyparty ${latest.tag} downloaded and checked.")
        return null
    }

    /** With an older copyparty on hand, a failed update is a warning, not a stop. */
    private fun problem(have: Boolean, why: String): String? {
        return if (have) {
            log.warn(why)
            log.info("Carrying on with the copyparty already downloaded.")
            null
        } else {
            why
        }
    }
}
