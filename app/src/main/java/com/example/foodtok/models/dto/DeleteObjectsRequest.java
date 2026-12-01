package com.example.foodtok.models.dto;

import java.util.ArrayList;
import java.util.List;

/** Body for Supabase Storage's bulk delete: {@code DELETE /object/{bucket}}. */
public class DeleteObjectsRequest {

  /** Object paths inside the bucket, e.g. {@code uid/post/0.jpg}. */
  public final List<String> prefixes;

  /**
   * Creates a request that deletes the given objects.
   *
   * @param prefixes object paths inside the bucket
   */
  public DeleteObjectsRequest(List<String> prefixes) {
    this.prefixes = new ArrayList<>(prefixes);
  }
}
