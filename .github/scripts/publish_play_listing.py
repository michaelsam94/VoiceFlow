#!/usr/bin/env python3
"""Publish the store listing, graphics, and Data safety form.

The workflow uploads the app bundle in a separate step. This script opens its
own edit for the listing, then submits Data safety outside that edit.
"""
import argparse
import json
import mimetypes
from pathlib import Path

import requests
from google.auth.transport.requests import Request
from google.oauth2 import service_account

API = "https://androidpublisher.googleapis.com/androidpublisher/v3/applications"
UPLOAD = "https://androidpublisher.googleapis.com/upload/androidpublisher/v3/applications"
SCOPE = "https://www.googleapis.com/auth/androidpublisher"


def token_for(credentials: Path) -> str:
    creds = service_account.Credentials.from_service_account_file(credentials, scopes=[SCOPE])
    creds.refresh(Request())
    return creds.token


def call(method: str, url: str, token: str, ok=(200,), **kwargs):
    headers = {"Authorization": f"Bearer {token}"}
    headers.update(kwargs.pop("headers", {}))
    response = requests.request(method, url, headers=headers, timeout=180, **kwargs)
    if response.status_code not in ok:
        raise SystemExit(f"{method} {url} failed ({response.status_code}): {response.text[:800]}")
    return response


def read_text(path: Path) -> str:
    if not path.is_file():
        raise SystemExit(f"missing {path}")
    return path.read_text(encoding="utf-8").strip()


def listings(submission: Path) -> dict:
    found = {}
    root = submission / "listing"
    if not root.is_dir():
        raise SystemExit(f"missing {root}")
    for locale in sorted(path for path in root.iterdir() if path.is_dir()):
        title = locale / "title.txt"
        if not title.is_file():
            continue
        found[locale.name] = {
            "language": locale.name,
            "title": read_text(title),
            "shortDescription": read_text(locale / "short-description.txt"),
            "fullDescription": read_text(locale / "full-description.txt"),
        }
    if not found:
        raise SystemExit(f"no listings in {root}")
    return found


def upload_image(token: str, package: str, edit_id: str, language: str, image_type: str, path: Path):
    mime = mimetypes.guess_type(path.name)[0] or "image/png"
    url = f"{UPLOAD}/{package}/edits/{edit_id}/listings/{language}/{image_type}?uploadType=media"
    call("POST", url, token, headers={"Content-Type": mime}, data=path.read_bytes())


def replace_images(token, package, edit_id, language, image_type, paths):
    call(
        "DELETE",
        f"{API}/{package}/edits/{edit_id}/listings/{language}/{image_type}",
        token,
        ok=(200, 204, 404),
    )
    for path in paths:
        upload_image(token, package, edit_id, language, image_type, path)


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--credentials", type=Path, required=True)
    parser.add_argument("--submission", type=Path, required=True)
    args = parser.parse_args()
    submission = args.submission.resolve()
    config_path = submission / "play.json"
    config = json.loads(read_text(config_path))
    package = config["packageName"]
    default_language = config["defaultLanguage"]
    token = token_for(args.credentials)

    edit = call("POST", f"{API}/{package}/edits", token, json={}).json()
    edit_id = edit["id"]
    base = f"{API}/{package}/edits/{edit_id}"

    call(
        "PUT",
        f"{base}/details",
        token,
        json={
            "defaultLanguage": default_language,
            "contactEmail": config["contactEmail"],
            "contactWebsite": config["contactWebsite"],
        },
    )
    privacy_url = config.get("privacyPolicyUrl")
    if privacy_url:
        print(f"privacy policy URL is set in Play Console, not by this API: {privacy_url}")

    store_listings = listings(submission)
    if default_language not in store_listings:
        raise SystemExit(f"default language {default_language} has no listing")
    for language, listing in store_listings.items():
        call("PUT", f"{base}/listings/{language}", token, json=listing)
        print(f"listing {language}")

    graphics = submission / "graphics"
    icon = graphics / "icon-512.png"
    feature = graphics / "feature-graphic.png"
    phones = sorted((graphics / "phone").glob("*.png"))
    for path in (icon, feature, *phones):
        if not path.is_file():
            raise SystemExit(f"missing {path}")
    if not phones:
        raise SystemExit(f"no phone screenshots in {graphics / 'phone'}")
    replace_images(token, package, edit_id, default_language, "icon", [icon])
    replace_images(token, package, edit_id, default_language, "featureGraphic", [feature])
    replace_images(token, package, edit_id, default_language, "phoneScreenshots", phones)
    print(f"graphics {len(phones)} phone screenshots")

    call("POST", f"{base}:commit", token)
    print("listing committed")

    safety = submission / "declarations" / "data-safety.csv"
    if not safety.is_file():
        raise SystemExit(f"missing {safety}")
    call(
        "POST",
        f"{API}/{package}/dataSafety",
        token,
        ok=(200, 204),
        json={"safetyLabels": safety.read_text(encoding="utf-8")},
    )
    print("data safety submitted")


if __name__ == "__main__":
    main()
