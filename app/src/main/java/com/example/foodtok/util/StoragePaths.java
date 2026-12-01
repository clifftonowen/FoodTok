package com.example.foodtok.util;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;

/**
 * Turns public Supabase Storage URLs back into object keys, so files can be deleted with the
 * Storage API. Pure Java, so it is unit tested without Android.
 */
public final class StoragePaths {

  private StoragePaths() {
  }

  /**
   * Returns the object key inside {@code bucket} that a public URL points at.
   *
   * <p>The URL's path is percent-decoded, because Storage stores the decoded key: a URL ending
   * in {@code my%20photo.jpg} names the object {@code my photo.jpg}. Any query string is
   * ignored.
   *
   * @param url public URL, e.g. {@code <base>object/public/images/uid/post/0.jpg}
   * @param storageBase the project's Storage base URL, ending in {@code /storage/v1/}
   * @param bucket the bucket the URL must belong to
   * @return the decoded key after the bucket, e.g. {@code uid/post/0.jpg}, or null if the URL
   *     is not a public URL in that bucket of this project, has a malformed escape, or has an
   *     empty, {@code .} or {@code ..} path segment after decoding. Dots inside a file name,
   *     such as {@code a..b.jpg}, are fine.
   */
  public static String objectPathFromPublicUrl(String url, String storageBase, String bucket) {
    if (url == null || storageBase == null || bucket == null) {
      return null;
    }
    String prefix = storageBase + "object/public/" + bucket + "/";
    if (!url.startsWith(prefix)) {
      return null;
    }
    String encoded = url.substring(prefix.length());
    int query = encoded.indexOf('?');
    if (query >= 0) {
      encoded = encoded.substring(0, query);
    }
    String path = percentDecode(encoded);
    if (path == null || !hasOnlyNamedSegments(path)) {
      return null;
    }
    return path;
  }

  /** True if every part of the key between slashes is a real name: not empty, "." or "..". */
  private static boolean hasOnlyNamedSegments(String path) {
    for (String segment : path.split("/", -1)) {
      if (segment.isEmpty() || segment.equals(".") || segment.equals("..")) {
        return false;
      }
    }
    return true;
  }

  /**
   * Decodes {@code %XX} escapes as UTF-8. Unlike URLDecoder it leaves {@code +} alone, which is
   * right for URL paths.
   *
   * @return the decoded text, or null if an escape is malformed
   */
  private static String percentDecode(String s) {
    ByteArrayOutputStream bytes = new ByteArrayOutputStream(s.length());
    for (int i = 0; i < s.length(); i++) {
      if (s.charAt(i) != '%') {
        int cp = s.codePointAt(i);
        byte[] plain = new String(Character.toChars(cp)).getBytes(StandardCharsets.UTF_8);
        bytes.write(plain, 0, plain.length);
        i += Character.charCount(cp) - 1;
        continue;
      }
      if (i + 2 >= s.length()) {
        return null;
      }
      int hi = Character.digit(s.charAt(i + 1), 16);
      int lo = Character.digit(s.charAt(i + 2), 16);
      if (hi < 0 || lo < 0) {
        return null;
      }
      bytes.write((hi << 4) | lo);
      i += 2;
    }
    return new String(bytes.toByteArray(), StandardCharsets.UTF_8);
  }
}
