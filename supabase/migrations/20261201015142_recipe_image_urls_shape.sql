-- Shape rules for photo posts, found in cross-review.
-- TEXT[] also accepts nested arrays like {{a,b},{c,d}}: they pass the max-10 and URL-prefix
-- checks, but the app's Gson model expects a flat list, so one such row breaks the whole feed.
-- NULL entries are dropped by the app anyway; refusing them keeps the data honest.
-- A post is a video or a carousel, never both: a row with both would show photos while the
-- player pool played the hidden video's sound.

ALTER TABLE public.recipes
  ADD CONSTRAINT recipes_image_urls_flat CHECK (
    array_ndims(image_urls) IS NULL OR array_ndims(image_urls) = 1),
  ADD CONSTRAINT recipes_image_urls_no_nulls CHECK (
    array_position(image_urls, NULL) IS NULL),
  ADD CONSTRAINT recipes_video_or_photos CHECK (
    video_url IS NULL OR cardinality(image_urls) = 0);
