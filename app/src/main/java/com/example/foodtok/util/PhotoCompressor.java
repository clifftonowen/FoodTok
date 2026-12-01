package com.example.foodtok.util;

import android.content.ContentResolver;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.net.Uri;

import androidx.annotation.NonNull;
import androidx.exifinterface.media.ExifInterface;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;

/**
 * Turns a picked photo into an upload-ready JPEG: upright, at most {@link #MAX_EDGE_PX} on its
 * longest side, and without the original EXIF block (so no GPS location leaks into the public
 * bucket). Runs blocking I/O, so call it off the main thread.
 */
public final class PhotoCompressor {

  /** Longest side of an uploaded photo, in pixels. */
  public static final int MAX_EDGE_PX = 1440;

  private static final int JPEG_QUALITY = 85;

  private PhotoCompressor() {
  }

  /**
   * Reads, rotates, shrinks and re-encodes one photo.
   *
   * @param context any context, used for its ContentResolver
   * @param uri content Uri returned by the photo picker
   * @return JPEG bytes
   * @throws IOException if the photo cannot be read or decoded
   */
  @NonNull
  public static byte[] compress(@NonNull Context context, @NonNull Uri uri) throws IOException {
    ContentResolver resolver = context.getContentResolver();

    BitmapFactory.Options bounds = new BitmapFactory.Options();
    bounds.inJustDecodeBounds = true;
    try (InputStream in = resolver.openInputStream(uri)) {
      if (in == null) {
        throw new IOException("Cannot open " + uri);
      }
      BitmapFactory.decodeStream(in, null, bounds);
    }
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
      throw new IOException("Unsupported image format");
    }

    BitmapFactory.Options decode = new BitmapFactory.Options();
    decode.inSampleSize =
        ImageSizing.computeInSampleSize(bounds.outWidth, bounds.outHeight, MAX_EDGE_PX);
    Bitmap bitmap;
    try (InputStream in = resolver.openInputStream(uri)) {
      bitmap = BitmapFactory.decodeStream(in, null, decode);
    }
    if (bitmap == null) {
      throw new IOException("Could not decode image");
    }

    int[] target = ImageSizing.fitWithin(bitmap.getWidth(), bitmap.getHeight(), MAX_EDGE_PX);
    Matrix matrix = new Matrix();
    matrix.postScale(
        (float) target[0] / bitmap.getWidth(), (float) target[1] / bitmap.getHeight());
    applyExifOrientation(matrix, resolver, uri);
    Bitmap upright = Bitmap.createBitmap(
        bitmap, 0, 0, bitmap.getWidth(), bitmap.getHeight(), matrix, true);
    if (upright != bitmap) {
      bitmap.recycle();
    }

    ByteArrayOutputStream out = new ByteArrayOutputStream();
    upright.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out);
    upright.recycle();
    return out.toByteArray();
  }

  /**
   * Turns the photo the way its EXIF orientation says. For the four mirrored orientations
   * (front cameras and some editors write those) AndroidX reports the angle assuming the mirror
   * comes first, so mirror, then rotate. The other order leaves orientations 5 and 7 upside down.
   */
  private static void applyExifOrientation(Matrix matrix, ContentResolver resolver, Uri uri) {
    try (InputStream in = resolver.openInputStream(uri)) {
      if (in == null) {
        return;
      }
      ExifInterface exif = new ExifInterface(in);
      if (exif.isFlipped()) {
        matrix.postScale(-1, 1);
      }
      matrix.postRotate(exif.getRotationDegrees());
    } catch (IOException e) {
      android.util.Log.w("PhotoCompressor", "No EXIF orientation for " + uri, e);
    }
  }
}
