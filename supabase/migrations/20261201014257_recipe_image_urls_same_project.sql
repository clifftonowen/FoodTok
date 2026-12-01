-- Photo URLs must point into this project's public "images" bucket. Without this an author could
-- store any URL, and every viewer's feed would fetch it (an IP-logging tracking pixel, say).
-- The project URL is written out because a CHECK cannot read settings; change it if the project
-- moves. video_url and thumbnail_url have the same gap and predate this change.

CREATE OR REPLACE FUNCTION public.all_recipe_image_urls(urls TEXT[], prefix TEXT)
RETURNS BOOLEAN
LANGUAGE sql IMMUTABLE
SET search_path = ''
AS $$
  SELECT NOT EXISTS (
    SELECT 1 FROM unnest(urls) AS u
    WHERE left(u, length(prefix)) <> prefix OR u LIKE '%..%'
  );
$$;

ALTER TABLE public.recipes
  ADD CONSTRAINT recipes_image_urls_in_images_bucket CHECK (
    public.all_recipe_image_urls(
      image_urls,
      'https://fpselsvrblnhygszdtbi.supabase.co/storage/v1/object/public/images/'));
