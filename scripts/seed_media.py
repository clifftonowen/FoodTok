#!/usr/bin/env python3
"""Seed FoodTok with prepared photo and video posts.

Uploads media to Supabase Storage and creates recipe rows the same way the app's
SupabaseRecipeService does, logged in as a normal FoodTok account (so row security
applies and the posts belong to that account).

Input is a JSON manifest (see --help). Media must already be prepared: photos as
upright, EXIF-free JPEGs, videos as H.264 MP4 with a matching thumbnail JPEG.

Credentials come from local.properties (gitignored):
  SUPABASE_URL, SUPABASE_ANON_KEY, SEED_EMAIL, SEED_PASSWORD

Usage:
  python scripts/seed_media.py MANIFEST.json --media-dir DIR [--dry-run]

Posts whose title already exists for the account are skipped, so a re-run is safe.
Only the Python standard library is used.
"""

import argparse
import json
import os
import sys
import urllib.error
import urllib.parse
import urllib.request
import uuid


def read_properties(path):
    props = {}
    with open(path, encoding="utf-8") as fh:
        for line in fh:
            line = line.strip()
            if not line or line.startswith("#") or "=" not in line:
                continue
            key, value = line.split("=", 1)
            props[key.strip()] = value.strip()
    return props


class Supabase:
    def __init__(self, url, anon_key):
        self.url = url.rstrip("/")
        self.anon_key = anon_key
        self.token = None
        self.user_id = None

    def _request(self, method, path, body=None, headers=None, raw=None):
        hdrs = {"apikey": self.anon_key}
        hdrs["Authorization"] = "Bearer " + (self.token or self.anon_key)
        if headers:
            hdrs.update(headers)
        data = raw
        if body is not None:
            data = json.dumps(body).encode("utf-8")
            hdrs["Content-Type"] = "application/json"
        req = urllib.request.Request(self.url + path, data=data, method=method, headers=hdrs)
        try:
            with urllib.request.urlopen(req, timeout=120) as resp:
                text = resp.read().decode("utf-8")
                return json.loads(text) if text else None
        except urllib.error.HTTPError as err:
            detail = err.read().decode("utf-8", "replace")
            raise RuntimeError(f"{method} {path} -> HTTP {err.code}: {detail}") from None

    def login(self, email, password):
        res = self._request("POST", "/auth/v1/token?grant_type=password",
                            {"email": email, "password": password})
        self.token = res["access_token"]
        self.user_id = res["user"]["id"]

    def title_exists(self, title):
        query = urllib.parse.urlencode({
            "select": "id", "author_id": "eq." + self.user_id, "title": "eq." + title})
        return bool(self._request("GET", "/rest/v1/recipes?" + query))

    def upload(self, bucket, storage_path, payload, content_type):
        self._request("POST", f"/storage/v1/object/{bucket}/{storage_path}", raw=payload,
                      headers={"Content-Type": content_type})
        # Same public URL shape the app builds from Constants.STORAGE_BASE_URL.
        return f"{self.url}/storage/v1/object/public/{bucket}/{storage_path}"

    def remove(self, objects):
        """Best-effort delete of (bucket, path) pairs uploaded for a post that was not created."""
        by_bucket = {}
        for bucket, path in objects:
            by_bucket.setdefault(bucket, []).append(path)
        for bucket, paths in by_bucket.items():
            try:
                self._request("DELETE", f"/storage/v1/object/{bucket}", {"prefixes": paths})
                print(f"  removed {len(paths)} uploaded file(s) from {bucket}")
            except Exception as err:  # report and carry on; the original error matters more
                print(f"  WARNING: could not remove {paths} from {bucket}: {err}")

    def ingredient_id(self, name):
        name = name.lower()
        query = urllib.parse.urlencode({"select": "id", "name": "eq." + name})
        rows = self._request("GET", "/rest/v1/ingredients?" + query)
        if rows:
            return rows[0]["id"]
        rows = self._request("POST", "/rest/v1/ingredients", {"name": name},
                             headers={"Prefer": "return=representation"})
        return rows[0]["id"]

    def create_recipe(self, row):
        rows = self._request("POST", "/rest/v1/recipes", row,
                             headers={"Prefer": "return=representation"})
        return rows[0]["id"]

    def link_ingredients(self, recipe_id, ingredients):
        rows = []
        seen = set()
        for item in ingredients:
            ing_id = self.ingredient_id(item["name"])
            if ing_id in seen:
                continue
            seen.add(ing_id)
            rows.append({"recipe_id": recipe_id, "ingredient_id": ing_id,
                         "quantity": item.get("quantity") or "to taste",
                         "is_optional": bool(item.get("optional", False))})
        if rows:
            self._request("POST", "/rest/v1/recipe_ingredients", rows)


MAX_PHOTOS = 10  # same limit as Recipe.MAX_PHOTOS and the recipes_image_urls_max_10 CHECK
IMAGES_BUCKET_MAX_BYTES = 5 * 1024 * 1024  # file_size_limit of the images bucket


def media_files(post, media_dir):
    """Every local file a post needs, in upload order, as (path, kind).

    kind is "jpeg" for anything uploaded to a public image bucket (photos, video thumbnails)
    and "video" for the clip, so checks follow the file's role, not its name.
    """
    if post.get("photos"):
        return [(os.path.join(media_dir, "photos", name), "jpeg") for name in post["photos"]]
    base = post["video"]
    return [(os.path.join(media_dir, "videos", base + ".mp4"), "video"),
            (os.path.join(media_dir, "thumbs", base + ".jpg"), "jpeg")]


def photo_metadata_problem(path):
    """Why the image file at path may not go to a public bucket, or None if it is clean."""
    with open(path, "rb") as fh:
        return jpeg_problem(fh.read())


def jpeg_problem(data):
    """Why these JPEG bytes may not go to a public bucket, or None if they are clean.

    Walks every marker, including those between the scans of a progressive JPEG, so metadata
    anywhere is found. APP1 holds EXIF and XMP (both can carry GPS) and APP13 holds IPTC; JFIF
    (APP0) and ICC colour profiles (APP2) are harmless.
    """
    if data[:2] != b"\xff\xd8":
        return "not a JPEG"
    i, n = 2, len(data)
    while i + 1 < n:
        if data[i] != 0xFF:
            i += 1  # inside entropy-coded scan data
            continue
        marker = data[i + 1]
        # 0xFF00 is an escaped data byte, 0xFFFF is fill, RST0-7 carry no length.
        if marker == 0x00 or marker == 0xFF or 0xD0 <= marker <= 0xD7:
            i += 2 if marker != 0xFF else 1
            continue
        if marker == 0xD9:  # end of image
            # Anything after it (a second image, appended EXIF) would be published unchecked.
            return None if i + 2 == n else "data after the end of the image"
        if i + 4 > n:
            return "truncated JPEG"
        if marker in (0xE1, 0xED):
            return "has EXIF/XMP/IPTC metadata"
        i += 2 + int.from_bytes(data[i + 2:i + 4], "big")  # skip the segment, then keep going
    return "no end-of-image marker"


def read_checked_jpeg(path):
    """The file's bytes, checked again just before upload.

    The preflight checks run earlier; if a sync or export replaced the file since, these are the
    bytes that would be published, so they are the ones that must be clean.
    """
    with open(path, "rb") as fh:
        data = fh.read()
    why = jpeg_problem(data)
    if why:
        raise SystemExit(f"{path}: {why} (file changed after the preflight check?)")
    if len(data) > IMAGES_BUCKET_MAX_BYTES:
        raise SystemExit(f"{path}: over the image size limit")
    return data


def seed_post(sb, post, media_dir, dry_run):
    title = post["title"]
    if sb.title_exists(title):
        print(f"skip (already posted): {title}")
        return
    kind = "photos" if post.get("photos") else "video"
    print(f"{'would post' if dry_run else 'posting'} [{kind}] {title}")
    if dry_run:
        return

    post_id = str(uuid.uuid4())
    row = {
        "author_id": sb.user_id,
        "title": title,
        "description": post.get("description", ""),
        "tags": post.get("tags", []),
        "prep_time_minutes": post.get("prep_time_minutes", 0),
        "cook_time_minutes": post.get("cook_time_minutes", 0),
        "estimated_calories": post.get("estimated_calories", 0),
    }
    # Every file sent for this post, so a failure before the recipe exists can remove them instead
    # of leaving them public with nothing pointing at them. A key is recorded before its upload,
    # because a timed-out upload may still have been stored.
    uploaded = []

    def put(bucket, path, payload, content_type):
        uploaded.append((bucket, path))
        return sb.upload(bucket, path, payload, content_type)

    try:
        if post.get("photos"):
            urls = []
            for i, name in enumerate(post["photos"]):
                urls.append(put("images", f"{sb.user_id}/{post_id}/{i}.jpg",
                                read_checked_jpeg(os.path.join(media_dir, "photos", name)),
                                "image/jpeg"))
            row["image_urls"] = urls
            row["thumbnail_url"] = urls[0]
        else:
            base = post["video"]
            with open(os.path.join(media_dir, "videos", base + ".mp4"), "rb") as fh:
                video = fh.read()
            row["video_url"] = put("videos", f"{sb.user_id}/{post_id}.mp4", video, "video/mp4")
            row["thumbnail_url"] = put("thumbnails", f"{sb.user_id}/{post_id}.jpg",
                                       read_checked_jpeg(
                                           os.path.join(media_dir, "thumbs", base + ".jpg")),
                                       "image/jpeg")
    except BaseException:
        sb.remove(uploaded)
        raise
    try:
        recipe_id = sb.create_recipe(row)
    except RuntimeError:
        # The server refused the row (HTTP error), so nothing uses the files. Network errors are
        # not caught: the row may have been saved, and its files must stay.
        sb.remove(uploaded)
        raise
    sb.link_ingredients(recipe_id, post.get("ingredients", []))
    print(f"  -> recipe {recipe_id}")


def main():
    parser = argparse.ArgumentParser(description=__doc__,
                                     formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("manifest", help="JSON file: {\"posts\": [...]} ")
    parser.add_argument("--media-dir", required=True,
                        help="folder holding photos/, videos/ and thumbs/")
    parser.add_argument("--properties", default="local.properties")
    parser.add_argument("--dry-run", action="store_true")
    args = parser.parse_args()

    props = read_properties(args.properties)
    missing = [k for k in ("SUPABASE_URL", "SUPABASE_ANON_KEY", "SEED_EMAIL", "SEED_PASSWORD")
               if not props.get(k)]
    if missing:
        sys.exit("Missing in local.properties: " + ", ".join(missing))

    with open(args.manifest, encoding="utf-8") as fh:
        posts = [p for p in json.load(fh)["posts"] if not p.get("skip")]

    # Fail before anything is uploaded, so a typo cannot leave a half-seeded post behind.
    absent = [f for p in posts for f, _ in media_files(p, args.media_dir)
              if not os.path.isfile(f)]
    if absent:
        sys.exit("Missing media files:\n  " + "\n  ".join(absent))

    # A carousel over the limit would upload every photo and then fail on the recipe row.
    too_many = [p["title"] for p in posts if len(p.get("photos") or []) > MAX_PHOTOS]
    if too_many:
        sys.exit(f"More than {MAX_PHOTOS} photos in: " + ", ".join(too_many))

    # The images bucket refuses files over its limit. Checking now stops a post from failing
    # half way through and leaving its earlier photos public with no recipe.
    too_big = [f for p in posts for f in (os.path.join(args.media_dir, "photos", name)
                                          for name in p.get("photos") or [])
               if os.path.getsize(f) > IMAGES_BUCKET_MAX_BYTES]
    if too_big:
        sys.exit(f"Photos over {IMAGES_BUCKET_MAX_BYTES // (1024 * 1024)} MB:\n  "
                 + "\n  ".join(too_big))

    # The buckets are public, so every image must be a stripped JPEG, whatever its file name.
    problems = [f"{f}: {why}" for p in posts for f, kind in media_files(p, args.media_dir)
                if kind == "jpeg"
                for why in [photo_metadata_problem(f)] if why]
    if problems:
        sys.exit("Images not safe to publish (strip metadata first):\n  " + "\n  ".join(problems))

    sb = Supabase(props["SUPABASE_URL"], props["SUPABASE_ANON_KEY"])
    sb.login(props["SEED_EMAIL"], props["SEED_PASSWORD"])
    print(f"logged in; {len(posts)} posts in manifest")
    for post in posts:
        seed_post(sb, post, args.media_dir, args.dry_run)


if __name__ == "__main__":
    main()
