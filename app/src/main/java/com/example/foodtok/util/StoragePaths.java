package com.example.foodtok.util;

/**
 * Turns public Supabase Storage URLs back into object paths, so files can be deleted with the
 * Storage API. Pure Java, so it is unit tested without Android.
 */
public final class StoragePaths {

  private StoragePaths() {
  }

  /**
   * Returns the object path inside {@code bucket} that a public URL points at.
   *
   * @param url public URL, e.g. {@code <base>object/public/images/uid/post/0.jpg}
   * @param storageBase the project's Storage base URL, ending in {@code /storage/v1/}
   * @param bucket the bucket the URL must belong to
   * @return the path after the bucket, e.g. {@code uid/post/0.jpg}, or null if the URL is not a
   *     public URL in that bucket of this project, or contains a {@code ..} segment
   */
  public static String objectPathFromPublicUrl(String url, String storageBase, String bucket) {
    if (url == null || storageBase == null || bucket == null) {
      return null;
    }
    String prefix = storageBase + "object/public/" + bucket + "/";
    if (!url.startsWith(prefix) || url.contains("..")) {
      return null;
    }
    String path = url.substring(prefix.length());
    return path.isEmpty() ? null : path;
  }
}
