-- Photo carousel posts.
-- A recipe is now either a video post (video_url set) or a photo post with 1 to 10 photos
-- (image_urls set, video_url null). For photo posts thumbnail_url holds the first photo, so grids
-- and profile tiles need no special case.

ALTER TABLE public.recipes
  ADD COLUMN IF NOT EXISTS image_urls TEXT[] NOT NULL DEFAULT '{}';

ALTER TABLE public.recipes
  ADD CONSTRAINT recipes_image_urls_max_10 CHECK (cardinality(image_urls) <= 10);

-- Public bucket for carousel photos. Objects live under "<user id>/<post id>/<index>.jpg".
-- The app re-encodes every photo to a JPEG of at most 1440 px, so 5 MB is generous.
-- Public buckets serve files by URL without a SELECT policy, so none is added: a SELECT
-- policy would also let anyone list every object in the bucket.
INSERT INTO storage.buckets (id, name, public, file_size_limit, allowed_mime_types)
VALUES ('images', 'images', true, 5242880, ARRAY['image/jpeg'])
ON CONFLICT (id) DO NOTHING;

-- Same folder rule as the avatars bucket: a user may only write under their own user id.
CREATE POLICY "Users upload recipe images to their own folder"
  ON storage.objects FOR INSERT TO authenticated
  WITH CHECK (bucket_id = 'images' AND (storage.foldername(name))[1] = auth.uid()::text);

CREATE POLICY "Users delete their own recipe images"
  ON storage.objects FOR DELETE TO authenticated
  USING (bucket_id = 'images' AND (storage.foldername(name))[1] = auth.uid()::text);
