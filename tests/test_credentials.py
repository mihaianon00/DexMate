"""Saved credentials must load back, whatever random padding they were saved with."""
import datetime
import json

import pytest
from cryptography.fernet import Fernet


@pytest.mark.parametrize("padding", [b"{\xff\x10\x20\x30", b"[\xff\x10\x20\x30", b'"\xff\x10\x20\x30',
                                     b"\x01\x02{\xff\x03"])
def test_credentials_load_when_padding_holds_a_json_start_byte(make_app, padding):
    # The file stores Fernet(random padding + JSON). Padding is os.urandom, so about
    # one save in ten puts '{', '[' or '"' in it; the app then lost the login at the
    # next start ("'utf-8' codec can't decode byte 0xff in position 1").
    app = make_app()
    saved = {"Nightscout": {"url": "https://x.example", "api_secret": "s"},
             "timestamp": datetime.datetime.now().isoformat()}
    token = Fernet(app.load_key()).encrypt(padding + json.dumps(saved).encode())

    assert app.decrypt_credentials(token) == saved
