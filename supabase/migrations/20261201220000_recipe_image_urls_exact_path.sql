-- Photo URLs must have exactly the shape the app and seed script write:
--   <prefix><user id>/<post id>/<0-9>.jpg
-- The earlier check only rejected a literal "..", so a percent-encoded one (%2E%2E) got through,
-- and a client could normalise it into a request outside the images bucket. Matching the whole
-- path rules out every escape, not just the ones we thought of. Photo indexes stop at 9 because a
-- post holds at most 10 photos (recipes_image_urls_max_10).

CREATE OR REPLACE FUNCTION public.all_recipe_image_urls(urls TEXT[], prefix TEXT)
RETURNS BOOLEAN
LANGUAGE sql IMMUTABLE
SET search_path = ''
AS $$
  SELECT NOT EXISTS (
    SELECT 1 FROM unnest(urls) AS u
    WHERE left(u, length(prefix)) <> prefix
       OR substr(u, length(prefix) + 1) !~
          '^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}/[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}/[0-9]\.jpg$'
  );
$$;

-- Re-adding the constraint re-checks every existing row against the new rule.
ALTER TABLE public.recipes DROP CONSTRAINT recipes_image_urls_in_images_bucket;
ALTER TABLE public.recipes
  ADD CONSTRAINT recipes_image_urls_in_images_bucket CHECK (
    public.all_recipe_image_urls(
      image_urls,
      'https://fpselsvrblnhygszdtbi.supabase.co/storage/v1/object/public/images/'));
