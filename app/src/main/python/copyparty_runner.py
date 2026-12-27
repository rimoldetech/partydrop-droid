"""Runs the downloaded copyparty-sfx.py inside the app's Python.

The sfx unpacks copyparty and runs it in this same process (it only starts a
second one when given -jN, which the app never passes). copyparty installs
signal handlers, which Python only allows on its main thread, so the app calls
run() from the thread that started Python.
"""

import io
import os
import re
import runpy
import signal
import sys
import threading
import traceback


# Terminal control codes other than colours: cursor moves, line clears,
# window titles. The Log screen isn't a terminal, so they'd show up as junk
# like "[A". Colour codes ("ESC [ ... m") stay; the Log screen draws them.
_ESCAPES = re.compile(r"\x1b\][^\x07\x1b]*(?:\x07|\x1b\\)|\x1b\[[0-?]*[ -/]*[@-~]|\x1b[@-Z\\-_]")
_COLOUR = re.compile(r"\x1b\[[0-9;]*m")


def _keep_colours(m):
    code = m.group(0)
    return code if _COLOUR.fullmatch(code) else ""


def clean(text):
    """text without carriage returns or non-colour terminal control codes."""
    return _ESCAPES.sub(_keep_colours, text).replace("\r", "")


class _Lines(io.TextIOBase):
    """stdout/stderr that go to the log file, a whole line at a time, so a
    control code split across two writes is still caught."""

    def __init__(self, f):
        self._f = f
        self._partial = ""

    def writable(self):
        return True

    def write(self, s):
        self._partial += s
        if "\n" in self._partial:
            lines, self._partial = self._partial.rsplit("\n", 1)
            self._f.write(clean(lines) + "\n")
            self._f.flush()
        return len(s)

    def flush(self):
        self._f.flush()

    def finish(self):
        if self._partial:
            self._f.write(clean(self._partial) + "\n")
            self._partial = ""
        self._f.flush()

    def isatty(self):
        return False


# The image types copyparty may make thumbnails of. Pillow goes by a file's
# content, not its name, and has readers for dozens of old and rare types that
# visitors could upload. The newest Pillow there is for Android, 11.0.0, has
# known memory bugs in several of them, like PSD (CVE-2026-25990). "JPEG" also
# covers MPO, the two-in-one photos some phones and cameras take. This Pillow
# is built without WebP, but a later one may not be.
_IMAGE_TYPES = ("JPEG", "PNG", "GIF", "WEBP")


def limit_image_types():
    """Makes Pillow open only _IMAGE_TYPES, for everything in this process."""
    try:
        from PIL import Image
    except ImportError:
        return
    pillow_open = Image.open

    def open_common(fp, mode="r", formats=None):
        wanted = _IMAGE_TYPES if formats is None else [f for f in formats if f.upper() in _IMAGE_TYPES]
        return pillow_open(fp, mode, wanted)

    Image.open = open_common


def run(sfx, argv, env, log_path, cwd):
    """Runs copyparty until it stops and returns its exit code.

    argv and env are flat lists of strings; env alternates names and values.
    cwd is where the config's relative paths (./hist, ./db) point.
    """
    os.chdir(str(cwd))
    for i in range(0, len(env) - 1, 2):
        os.environ[str(env[i])] = str(env[i + 1])

    log = open(str(log_path), "a", buffering=1, encoding="utf-8", errors="replace")
    out = _Lines(log)
    sys.stdout = sys.stderr = out
    sys.stdin = io.StringIO("")
    sys.argv = [str(sfx)] + [str(a) for a in argv]
    limit_image_types()
    try:
        runpy.run_path(str(sfx), run_name="__main__")
        return 0
    except SystemExit as ex:
        code = ex.code
        if code is None:
            return 0
        if isinstance(code, int):
            return code
        print(code)
        return 1
    except BaseException:
        traceback.print_exc()
        return 1
    finally:
        out.finish()


def stop():
    """Asks copyparty to shut down, the same as Ctrl+C in a terminal.

    The signal goes to Python's main thread, where copyparty waits. Sent to
    the whole process it can land on any of the app's threads, and then
    copyparty's main thread never wakes up to handle it.
    """
    signal.pthread_kill(threading.main_thread().ident, signal.SIGINT)


def python_version():
    return sys.version.split()[0]
