package com.example.foodtok.ui;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.PickVisualMediaRequest;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.example.foodtok.R;
import com.example.foodtok.models.Recipe;

import java.util.ArrayList;
import java.util.List;

/**
 * Fragment for the Create tab. Offers three ways to start a post: record a video, pick a video
 * from the gallery, or pick up to {@link #MAX_PHOTOS} photos for a swipeable photo post.
 */
public class CreateFragment extends Fragment {

  /** Largest photo carousel a single post can hold. */
  public static final int MAX_PHOTOS = Recipe.MAX_PHOTOS;

  private final ActivityResultLauncher<Intent> cameraLauncher =
      registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
        // Check if the user successfully recorded a video and didn't cancel
        if (result.getResultCode() == android.app.Activity.RESULT_OK && result.getData() != null) {
          Uri recordedVideoUri = result.getData().getData();
          if (recordedVideoUri != null) {
            onMediaSelected(recordedVideoUri);
          }
        }
      });

  private final ActivityResultLauncher<String> galleryLauncher =
      registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
        if (uri == null) return;
        // TODO: pass selected media Uri to the caption/post screen (Step 2)
        onMediaSelected(uri);
      });

  private final ActivityResultLauncher<PickVisualMediaRequest> photosLauncher =
      registerForActivityResult(
          new ActivityResultContracts.PickMultipleVisualMedia(MAX_PHOTOS), this::onPhotosSelected);

  @Nullable
  @Override
  public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
    return inflater.inflate(R.layout.fragment_create, container, false);
  }

  @Override
  public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
    super.onViewCreated(view, savedInstanceState);

    view.findViewById(R.id.btn_open_camera).setOnClickListener(v -> openCamera());
    view.findViewById(R.id.btn_open_gallery).setOnClickListener(v -> openGallery());
    view.findViewById(R.id.btn_open_photos).setOnClickListener(v -> openPhotoPicker());
  }

  // --- Private helpers ---

  private void openCamera() {
    // Launches the device's built-in video camera
    Intent intent = new Intent(MediaStore.ACTION_VIDEO_CAPTURE);
    cameraLauncher.launch(intent);
  }

  private void openGallery() {
    // "video/*" lets the user pick any video from their library
    galleryLauncher.launch("video/*");
  }

  private void openPhotoPicker() {
    photosLauncher.launch(new PickVisualMediaRequest.Builder()
        .setMediaType(ActivityResultContracts.PickVisualMedia.ImageOnly.INSTANCE)
        .build());
  }

  private void onPhotosSelected(List<Uri> uris) {
    if (uris == null || uris.isEmpty()) {
      return;
    }
    // The fallback document picker on older Androids does not enforce the limit.
    if (uris.size() > MAX_PHOTOS) {
      Toast.makeText(requireContext(),
          getString(R.string.create_too_many_photos, MAX_PHOTOS), Toast.LENGTH_LONG).show();
      uris = uris.subList(0, MAX_PHOTOS);
    }
    ArrayList<String> uriStrings = new ArrayList<>();
    for (Uri uri : uris) {
      uriStrings.add(uri.toString());
    }
    Bundle args = new Bundle();
    args.putStringArrayList(UploadRecipeFragment.ARG_IMAGE_URIS, uriStrings);
    openUploadForm(args);
  }

  private void onMediaSelected(Uri mediaUri) {
    Bundle args = new Bundle();
    args.putString("video_uri", mediaUri.toString());
    openUploadForm(args);
  }

  private void openUploadForm(Bundle args) {
    UploadRecipeFragment uploadFragment = new UploadRecipeFragment();
    uploadFragment.setArguments(args);
    requireActivity().getSupportFragmentManager()
        .beginTransaction()
        .replace(R.id.fragmentContainer, uploadFragment)
        .addToBackStack(null) // Allows the user to press 'Back' to select a different video
        .commit();
  }
}
