"""The update check asks this fork and offers the right download for each system."""
import pytest

from conftest import dexmate

ORIGINAL_CHECK = dexmate.GlucoseWidget.check_for_updates  # make_app stubs it out

FORK_LATEST = "https://api.github.com/repos/mihaianon00/DexMate/releases/latest"
RELEASE_FILES = ["DexMate-2.3.0-android.apk", "DexMate-Setup-2.3.0-windows.exe", "dexmate_2.3.0_linux_amd64.deb",
                 "DexMate-2.3.0-linux-x86_64.AppImage"]


class _Response:
    def __init__(self, payload):
        self._payload = payload

    def raise_for_status(self):
        pass

    def json(self):
        return self._payload


class _InlineThread:
    def __init__(self, target, daemon=None):
        self._target = target

    def start(self):
        self._target()


@pytest.fixture
def run_check(make_app, monkeypatch):
    """run_check(platform, tag, files) -> (asked_url, [(version, url)] offered)."""
    def run(platform_name, tag="v2.3.0", files=RELEASE_FILES):
        app = make_app()
        asked, offered = [], []
        release = {"tag_name": tag,
                   "assets": [{"name": n, "browser_download_url": "u/" + n} for n in files]}

        def fake_get(url, timeout=None):
            asked.append(url)
            return _Response(release)

        monkeypatch.setattr(dexmate.requests, "get", fake_get)
        monkeypatch.setattr(dexmate.threading, "Thread", _InlineThread)
        monkeypatch.setattr(app, "get_current_platform", lambda: platform_name)
        monkeypatch.setattr(app, "notify_update_available", lambda v, u: offered.append((v, u)))
        ORIGINAL_CHECK(app)
        return asked, offered
    return run


def test_update_check_asks_the_fork(run_check):
    asked, _ = run_check("windows")
    assert asked == [FORK_LATEST]


def test_update_offers_installer_on_windows(run_check):
    _, offered = run_check("windows")
    assert offered == [("2.3.0", "u/DexMate-Setup-2.3.0-windows.exe")]


def test_update_offers_linux_package_on_linux(run_check):
    _, offered = run_check("linux")
    assert len(offered) == 1
    assert offered[0][1].endswith(("linux_amd64.deb", "linux-x86_64.AppImage"))


def test_update_offers_appimage_named_without_linux(run_check):
    _, offered = run_check("linux", files=["DexMate-2.3.0-x86_64.AppImage"])
    assert offered == [("2.3.0", "u/DexMate-2.3.0-x86_64.AppImage")]


def test_no_update_for_same_version(run_check):
    _, offered = run_check("windows", tag="v2.2.0")
    assert offered == []


LINUX_FILES = ["dexmate_2.3.0_linux_amd64.deb", "DexMate-2.3.0-linux-x86_64.AppImage"]


@pytest.mark.parametrize("files", [LINUX_FILES, LINUX_FILES[::-1]])
def test_appimage_user_is_offered_the_appimage(run_check, monkeypatch, files):
    # The AppImage runtime sets APPIMAGE; GitHub lists assets in no fixed order
    monkeypatch.setenv("APPIMAGE", "/home/u/DexMate-2.1.0-linux-x86_64.AppImage")
    _, offered = run_check("linux", files=files)
    assert offered == [("2.3.0", "u/DexMate-2.3.0-linux-x86_64.AppImage")]


@pytest.mark.parametrize("files", [LINUX_FILES, LINUX_FILES[::-1]])
def test_deb_user_is_offered_the_deb(run_check, monkeypatch, files):
    monkeypatch.delenv("APPIMAGE", raising=False)
    _, offered = run_check("linux", files=files)
    assert offered == [("2.3.0", "u/dexmate_2.3.0_linux_amd64.deb")]
