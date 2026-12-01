package com.example.foodtok.ui;

import android.content.Context;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputFilter;
import android.text.Spanned;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.NumberPicker;
import android.widget.TextView;
import android.widget.Toast;

import android.graphics.Bitmap;
import android.media.MediaMetadataRetriever;
import android.os.Handler;
import android.os.Looper;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.bumptech.glide.Glide;
import com.example.foodtok.R;
import com.example.foodtok.auth.AuthManager;
import com.example.foodtok.models.Ingredient;
import com.example.foodtok.models.IngredientInput;
import com.example.foodtok.models.Recipe;
import com.example.foodtok.services.RecipeCallback;
import com.example.foodtok.services.RecipeServiceProvider;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
/**
 * Fragment that lets a user fill in the metadata for a newly recorded/selected
 * video, or a set of photos, and post it as a Recipe. Receives either the video Uri
 * ({@code video_uri}) or the photo Uris ({@link #ARG_IMAGE_URIS}) as arguments.
 *
 * Only the title is required — all other fields are optional and can be
 * filled in by the Gemini enrichment service after posting.
 */
public class UploadRecipeFragment extends Fragment {

  private static final String ARG_VIDEO_URI = "video_uri";

  /** Argument key for the photo Uris of a photo post, as strings in display order. */
  public static final String ARG_IMAGE_URIS = "image_uris";

  private static final String STATE_TAGS = "draft_tags";
  private static final String STATE_INGREDIENT_NAMES = "draft_ingredient_names";
  private static final String STATE_INGREDIENT_QUANTITIES = "draft_ingredient_quantities";
  private static final String STATE_FORM_ID = "form_id";
  private static final Handler MAIN = new Handler(Looper.getMainLooper());

  // NumberPicker bounds for prep/cook times
  private static final int TIME_MIN = 0;
  private static final int TIME_MAX = 240; // 4 hours is a reasonable upper bound
  private static final int PREP_TIME_DEFAULT = 10;
  private static final int COOK_TIME_DEFAULT = 20;

  private Uri videoUri;
  private final List<Uri> imageUris = new ArrayList<>();

  private ImageView videoThumbnail;
  private TextView photoCountBadge;
  private EditText titleInput;
  private EditText tagNameInput;
  private Button addTagButton;
  private LinearLayout tagList;
  private EditText ingredientNameInput;
  private EditText ingredientQuantityInput;
  private Button addIngredientButton;
  private LinearLayout ingredientList;
  private NumberPicker prepTimePicker;
  private NumberPicker cookTimePicker;
  private EditText caloriesInput;
  private EditText instructionsInput;
  private Button postButton;
  private UploadStatusViewModel uploadStatus;
  /** Tells this form apart from others, so only the form that posted closes when it is done. */
  private String formId;

  // Tag and ingredient rows kept across view recreation; see snapshotDraft().
  private ArrayList<String> draftTags;
  private ArrayList<String> draftIngredientNames;
  private ArrayList<String> draftIngredientQuantities;

  /**
     * Factory method — preferred way to construct this fragment so the video
     * Uri survives configuration changes via the arguments Bundle.
     */
  public static UploadRecipeFragment newInstance(Uri videoUri) {
    UploadRecipeFragment fragment = new UploadRecipeFragment();
    Bundle args = new Bundle();
    args.putParcelable(ARG_VIDEO_URI, videoUri);
    fragment.setArguments(args);
    return fragment;
  }

  @Override
  public void onCreate(@Nullable Bundle savedInstanceState) {
    super.onCreate(savedInstanceState);
    if (savedInstanceState != null) {
      formId = savedInstanceState.getString(STATE_FORM_ID);
      draftTags = savedInstanceState.getStringArrayList(STATE_TAGS);
      draftIngredientNames = savedInstanceState.getStringArrayList(STATE_INGREDIENT_NAMES);
      draftIngredientQuantities =
          savedInstanceState.getStringArrayList(STATE_INGREDIENT_QUANTITIES);
    }
    if (formId == null) {
      formId = UUID.randomUUID().toString();
    }
    if (getArguments() != null) {
      // Retrieve as String, then parse to Uri
      String uriString = getArguments().getString(ARG_VIDEO_URI);
      if (uriString != null) {
        videoUri = Uri.parse(uriString);
      }
      ArrayList<String> imageStrings = getArguments().getStringArrayList(ARG_IMAGE_URIS);
      if (imageStrings != null) {
        for (String image : imageStrings) {
          imageUris.add(Uri.parse(image));
        }
      }
    }
  }

  @Nullable
  @Override
  public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
    return inflater.inflate(R.layout.fragment_upload_recipe, container, false);
  }

  @Override
  public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
    super.onViewCreated(view, savedInstanceState);

    bindViews(view);
    restoreDraft();
    setupInputFilters();
    setupNumberPickers();
    if (imageUris.isEmpty()) {
      setupVideoPreview();
    } else {
      setupPhotoPreview();
    }

    addTagButton.setOnClickListener(v -> addTagRow());
    addIngredientButton.setOnClickListener(v -> addIngredientRow());
    postButton.setOnClickListener(v -> postRecipe());

    // Activity scope: an upload keeps running after the user leaves this form, and a new form
    // must still see it.
    uploadStatus = new ViewModelProvider(requireActivity()).get(UploadStatusViewModel.class);
    uploadStatus.getStatus().observe(getViewLifecycleOwner(), this::renderUploadStatus);
  }

  private void bindViews(View view) {
    videoThumbnail = view.findViewById(R.id.videoThumbnail);
    photoCountBadge = view.findViewById(R.id.photoCountBadge);
    titleInput = view.findViewById(R.id.titleInput);
    tagNameInput = view.findViewById(R.id.tagNameInput);
    addTagButton = view.findViewById(R.id.addTagButton);
    tagList = view.findViewById(R.id.tagList);
    ingredientNameInput = view.findViewById(R.id.ingredientNameInput);
    ingredientQuantityInput = view.findViewById(R.id.ingredientQuantityInput);
    addIngredientButton = view.findViewById(R.id.addIngredientButton);
    ingredientList = view.findViewById(R.id.ingredientList);
    prepTimePicker = view.findViewById(R.id.prepTimePicker);
    cookTimePicker = view.findViewById(R.id.cookTimePicker);
    caloriesInput = view.findViewById(R.id.caloriesInput);
    instructionsInput = view.findViewById(R.id.instructionsInput);
    postButton = view.findViewById(R.id.postButton);
  }

  /**
     * Prevents commas and whitespace from being typed into the tag and
     * ingredient inputs at the character level — much better UX than rejecting
     * the whole entry on submit.
     */
  private void setupInputFilters() {
    InputFilter noCommasOrSpaces = (source, start, end, dest, dstart, dend) -> {
      for (int i = start; i < end; i++) {
        char c = source.charAt(i);
        if (c == ',' || Character.isWhitespace(c)) {
          return ""; // reject the character
        }
      }
      return null; // accept as-is
    };

    tagNameInput.setFilters(new InputFilter[]{noCommasOrSpaces});
    ingredientNameInput.setFilters(new InputFilter[]{noCommasOrSpaces});
  }

  private void setupNumberPickers() {
    prepTimePicker.setMinValue(TIME_MIN);
    prepTimePicker.setMaxValue(TIME_MAX);
    prepTimePicker.setValue(PREP_TIME_DEFAULT);
    prepTimePicker.setWrapSelectorWheel(false);

    cookTimePicker.setMinValue(TIME_MIN);
    cookTimePicker.setMaxValue(TIME_MAX);
    cookTimePicker.setValue(COOK_TIME_DEFAULT);
    cookTimePicker.setWrapSelectorWheel(false);
  }

  private void setupPhotoPreview() {
    videoThumbnail.setContentDescription("Photo preview");
    Glide.with(videoThumbnail).load(imageUris.get(0)).fitCenter().into(videoThumbnail);
    // The layout's hint talks about "your video"; photo posts have none.
    instructionsInput.setHint(R.string.upload_instructions_hint_photos);
    if (imageUris.size() > 1) {
      photoCountBadge.setText(getString(R.string.upload_more_photos, imageUris.size() - 1));
      photoCountBadge.setVisibility(View.VISIBLE);
    }
  }

  private void setupVideoPreview() {
    if (videoUri == null || getContext() == null) {
      return;
    }

    // 1. Setup the native threading components
    ExecutorService executor = Executors.newSingleThreadExecutor();
    Handler mainHandler = new Handler(Looper.getMainLooper());

    // 2. Push the heavy work to the background thread
    executor.execute(() -> {
      Bitmap thumbnail = null;
      MediaMetadataRetriever retriever = new MediaMetadataRetriever();

      try {
        // Point the retriever at your video file
        retriever.setDataSource(getContext(), videoUri);

        // Extract a frame at the 1-second mark (1,000,000 microseconds)
        thumbnail = retriever.getFrameAtTime(1000000, MediaMetadataRetriever.OPTION_CLOSEST_SYNC);
      } catch (Exception e) {
        e.printStackTrace();
      } finally {
        // finally block to prevent memory leaks
        try {
          retriever.release();
        } catch (Exception e) {
          e.printStackTrace();
        }
      }

      // 3. The background work is done. Pass the image back to the Main UI Thread
      final Bitmap finalThumbnail = thumbnail;
      mainHandler.post(() -> {
        if (finalThumbnail != null && videoThumbnail != null) {
          videoThumbnail.setImageBitmap(finalThumbnail);
        } else {
          Toast.makeText(getContext(), "Could not load video preview", Toast.LENGTH_SHORT).show();
        }
      });
    });
  }

  /**
     * Adds a tag row to the dynamic list. The input filter already blocks
     * commas and whitespace, so we only need to check for empty and duplicate.
     */
  private void addTagRow() {
    String name = tagNameInput.getText().toString().trim();
    if (name.isEmpty()) {
      Toast.makeText(requireContext(), "Enter a tag", Toast.LENGTH_SHORT).show();
      return;
    }
    if (rowExists(tagList, name)) {
      Toast.makeText(requireContext(), "Tag already added", Toast.LENGTH_SHORT).show();
      return;
    }

    addTagView(name);
    tagNameInput.setText("");
  }

  private void addTagView(String name) {
    tagList.addView(buildRow("#" + name, name));
  }

  /**
     * Adds an ingredient row to the dynamic list. Same duplicate protection
     * as tags. Quantity is captured as free-text alongside the name and
     * stored in the row's tag as a {@code String[]{name, quantity}} pair.
     * Allergen status isn't tracked per-ingredient — that's handled by the
     * user profile blacklist and Gemini enrichment.
     */
  private void addIngredientRow() {
    String name = ingredientNameInput.getText().toString().trim();
    String quantity = ingredientQuantityInput.getText().toString().trim();
    if (name.isEmpty()) {
      Toast.makeText(requireContext(), "Enter an ingredient name", Toast.LENGTH_SHORT).show();
      return;
    }
    if (ingredientRowExists(name)) {
      Toast.makeText(requireContext(), "Ingredient already added", Toast.LENGTH_SHORT).show();
      return;
    }
    if (quantity.isEmpty()) {
      quantity = "1";
    }

    addIngredientView(name, quantity);
    ingredientNameInput.setText("");
    ingredientQuantityInput.setText("");
  }

  private void addIngredientView(String name, String quantity) {
    LinearLayout row = buildRow("• " + name + "  (" + quantity + ")", name);
    row.setTag(new String[]{name, quantity});
    ingredientList.addView(row);
  }

  /**
   * Copies the added tag and ingredient rows into fields. Those rows are built in code, so
   * Android does not restore them when it recreates the view (rotation, theme change); without
   * this the user would post an empty list without noticing.
   */
  private void snapshotDraft() {
    if (tagList == null || ingredientList == null) {
      return;
    }
    draftTags = new ArrayList<>();
    for (int i = 0; i < tagList.getChildCount(); i++) {
      Object tag = tagList.getChildAt(i).getTag();
      if (tag instanceof String) {
        draftTags.add((String) tag);
      }
    }
    draftIngredientNames = new ArrayList<>();
    draftIngredientQuantities = new ArrayList<>();
    for (int i = 0; i < ingredientList.getChildCount(); i++) {
      Object tag = ingredientList.getChildAt(i).getTag();
      if (tag instanceof String[] && ((String[]) tag).length >= 2) {
        draftIngredientNames.add(((String[]) tag)[0]);
        draftIngredientQuantities.add(((String[]) tag)[1]);
      }
    }
  }

  /** Rebuilds the rows saved by {@link #snapshotDraft()} into a fresh view. */
  private void restoreDraft() {
    if (draftTags != null) {
      for (String tag : draftTags) {
        addTagView(tag);
      }
    }
    if (draftIngredientNames != null && draftIngredientQuantities != null) {
      int n = Math.min(draftIngredientNames.size(), draftIngredientQuantities.size());
      for (int i = 0; i < n; i++) {
        addIngredientView(draftIngredientNames.get(i), draftIngredientQuantities.get(i));
      }
    }
  }

  @Override
  public void onSaveInstanceState(@NonNull Bundle outState) {
    super.onSaveInstanceState(outState);
    outState.putString(STATE_FORM_ID, formId);
    snapshotDraft();
    if (draftTags != null) {
      outState.putStringArrayList(STATE_TAGS, draftTags);
      outState.putStringArrayList(STATE_INGREDIENT_NAMES, draftIngredientNames);
      outState.putStringArrayList(STATE_INGREDIENT_QUANTITIES, draftIngredientQuantities);
    }
  }

  @Override
  public void onDestroyView() {
    // A fragment on the back stack loses its view but keeps its fields; save the rows first.
    snapshotDraft();
    super.onDestroyView();
  }

  /** Case-insensitive duplicate check against the String[]-tagged ingredient rows. */
  private boolean ingredientRowExists(String name) {
    String lower = name.toLowerCase();
    for (int i = 0; i < ingredientList.getChildCount(); i++) {
      Object tag = ingredientList.getChildAt(i).getTag();
      if (tag instanceof String[]) {
        String existing = ((String[]) tag)[0];
        if (existing != null && existing.toLowerCase().equals(lower)) {
          return true;
        }
      }
    }
    return false;
  }

  /**
     * Builds a row with a label and a remove button. The underlying data
     * (the raw name) is stored in the row's tag for retrieval at submit time.
     */
  private LinearLayout buildRow(String displayText, String dataValue) {
    LinearLayout row = new LinearLayout(requireContext());
    row.setOrientation(LinearLayout.HORIZONTAL);
    row.setPadding(0, 8, 0, 8);

    TextView nameView = new TextView(requireContext());
    LinearLayout.LayoutParams nameParams = new LinearLayout.LayoutParams(
        0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
    nameView.setLayoutParams(nameParams);
    nameView.setText(displayText);
    nameView.setTextSize(15);

    Button removeButton = new Button(requireContext());
    removeButton.setText("✕");
    // Need a final reference for the lambda to remove the correct row
    final LinearLayout rowRef = row;
    removeButton.setOnClickListener(v -> {
      ViewGroup parent = (ViewGroup) rowRef.getParent();
      if (parent != null) parent.removeView(rowRef);
    });

    row.addView(nameView);
    row.addView(removeButton);
    row.setTag(dataValue);
    return row;
  }

  /**
     * Checks if a row with the given name (case-insensitive) already exists
     * in the given container.
     */
  private boolean rowExists(LinearLayout container, String name) {
    String lower = name.toLowerCase();
    for (int i = 0; i < container.getChildCount(); i++) {
      Object tag = container.getChildAt(i).getTag();
      if (tag instanceof String && ((String) tag).toLowerCase().equals(lower)) {
        return true;
      }
    }
    return false;
  }

  /**
     * Validates the form, builds a Recipe from the inputs, and triggers
     * the post action. Only title and video are required — everything else
     * can be left blank and filled in later by the enrichment service.
     */
  private void postRecipe() {
    String title = titleInput.getText().toString().trim();
    if (title.isEmpty()) {
      Toast.makeText(requireContext(), "Title is required",
          Toast.LENGTH_SHORT).show();
      titleInput.requestFocus();
      return;
    }
    if (videoUri == null && imageUris.isEmpty()) {
      Toast.makeText(requireContext(), "No video or photos selected",
          Toast.LENGTH_SHORT).show();
      return;
    }
    if (AuthManager.getInstance().getCurrentUser() == null) {
      Toast.makeText(requireContext(), "Please log in first",
          Toast.LENGTH_SHORT).show();
      return;
    }

    // Collect tags
    List<String> tagValues = new ArrayList<>();
    for (int i = 0; i < tagList.getChildCount(); i++) {
      Object tag = tagList.getChildAt(i).getTag();
      if (tag instanceof String) {
        tagValues.add((String) tag);
      }
    }

    // Collect ingredients (name + quantity pairs)
    List<IngredientInput> ingredientValues = new ArrayList<>();
    for (int i = 0; i < ingredientList.getChildCount(); i++) {
      Object tag = ingredientList.getChildAt(i).getTag();
      if (tag instanceof String[]) {
        String[] pair = (String[]) tag;
        if (pair.length >= 2 && pair[0] != null) {
          ingredientValues.add(new IngredientInput(pair[0], pair[1]));
        }
      }
    }

    String description =
        instructionsInput.getText().toString().trim();
    int prepTime = prepTimePicker.getValue();
    int cookTime = cookTimePicker.getValue();
    double calories = parseDoubleSafe(
        caloriesInput.getText().toString(), 0.0);

    // Also guards double taps, and any form opened while an earlier upload still runs.
    if (!uploadStatus.tryStart(formId)) {
      return;
    }

    RecipeCallback callback = buildUploadCallback();
    String[] tags = tagValues.toArray(new String[0]);
    if (imageUris.isEmpty()) {
      RecipeServiceProvider.getRecipeService().uploadRecipe(
          requireContext(), videoUri, title, description, tags, ingredientValues,
          prepTime, cookTime, calories, callback);
    } else {
      RecipeServiceProvider.getRecipeService().uploadPhotoRecipe(
          requireContext(), new ArrayList<>(imageUris), title, description, tags,
          ingredientValues, prepTime, cookTime, calories, callback);
    }
  }

  /**
   * The callback reports into the ViewModel rather than this fragment, because the fragment
   * that started the upload may have been recreated or closed by the time it finishes. If no
   * form is left to show the result, the callback shows it itself and clears the state, so the
   * next form the user opens starts fresh.
   */
  private RecipeCallback buildUploadCallback() {
    UploadStatusViewModel status = uploadStatus;
    Context appContext = requireContext().getApplicationContext();
    return new RecipeCallback() {
      @Override
      public void onSuccess(Recipe recipe) {
        String title = recipe.getTitle();
        MAIN.post(() -> {
          if (status.hasForm()) {
            status.succeed(title);
          } else {
            Toast.makeText(appContext, postedText(title), Toast.LENGTH_LONG).show();
            status.acknowledge();
          }
        });
      }

      @Override
      public void onError(String message) {
        MAIN.post(() -> {
          if (status.hasForm()) {
            status.fail(message);
          } else {
            Toast.makeText(appContext, failedText(message), Toast.LENGTH_LONG).show();
            status.acknowledge();
          }
        });
      }
    };
  }

  private static String postedText(String title) {
    return "Recipe \"" + title + "\" posted!";
  }

  private static String failedText(String message) {
    return "Upload failed: " + message;
  }

  /** Shows the upload state; runs again for a recreated form, so it restores it too. */
  private void renderUploadStatus(UploadStatusViewModel.Status status) {
    switch (status.phase) {
      case UPLOADING:
        postButton.setEnabled(false);
        postButton.setText("Uploading…");
        break;
      case DONE:
        uploadStatus.acknowledge();
        Toast.makeText(requireContext(), postedText(status.message), Toast.LENGTH_LONG).show();
        // Only the form that posted closes; a form opened meanwhile may hold a new draft.
        if (formId.equals(status.ownerId)
            && getParentFragmentManager().getBackStackEntryCount() > 0) {
          getParentFragmentManager().popBackStack();
        }
        break;
      case FAILED:
        uploadStatus.acknowledge();
        Toast.makeText(requireContext(), failedText(status.message), Toast.LENGTH_LONG).show();
        break;
      case IDLE:
      default:
        postButton.setEnabled(true);
        postButton.setText("Post");
        break;
    }
  }

  private double parseDoubleSafe(String s, double fallback) {
    try {
      return Double.parseDouble(s.trim());
    } catch (NumberFormatException e) {
      return fallback;
    }
  }
}