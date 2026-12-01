-- Storage only deletes objects the caller can SELECT, so without this the DELETE policy in
-- 20261201003908_recipe_image_urls.sql removed nothing. Scoped to the caller's own folder, so
-- the bucket still cannot be listed by anyone else. Public photo URLs do not depend on it.
CREATE POLICY "Users can see their own recipe images"
  ON storage.objects FOR SELECT TO authenticated
  USING (bucket_id = 'images' AND (storage.foldername(name))[1] = auth.uid()::text);
