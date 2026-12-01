package com.example.foodtok.ui;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

/**
 * Holds the state of one recipe upload for {@link UploadRecipeFragment}. A ViewModel outlives
 * the fragment's views when Android recreates them (rotation, dark mode, split screen), so a
 * recreated form still knows an upload is running and keeps Post disabled. Without this a
 * second tap could start a duplicate post.
 */
public class UploadStatusViewModel extends ViewModel {

  /** Where an upload is. */
  public enum Phase {
    /** Nothing sent yet, or a failure was already shown. */
    IDLE,
    /** Upload running; Post must stay disabled. */
    UPLOADING,
    /** Recipe created. */
    DONE,
    /** Upload failed; {@link Status#message} says why. */
    FAILED
  }

  /** Immutable snapshot of the upload state. */
  public static final class Status {
    /** Current phase. */
    public final Phase phase;
    /** Recipe title on success, error text on failure, otherwise null. */
    public final String message;

    Status(Phase phase, String message) {
      this.phase = phase;
      this.message = message;
    }
  }

  private final MutableLiveData<Status> status =
      new MutableLiveData<>(new Status(Phase.IDLE, null));

  /**
   * Returns the upload state to observe.
   *
   * @return live upload state
   */
  public LiveData<Status> getStatus() {
    return status;
  }

  /**
   * Marks an upload as started, unless one is already running.
   *
   * @return true if the caller may start the upload
   */
  public boolean tryStart() {
    Status current = status.getValue();
    if (current != null && current.phase == Phase.UPLOADING) {
      return false;
    }
    status.setValue(new Status(Phase.UPLOADING, null));
    return true;
  }

  /**
   * Records success. Safe to call from any thread.
   *
   * @param title the posted recipe's title
   */
  public void succeed(String title) {
    status.postValue(new Status(Phase.DONE, title));
  }

  /**
   * Records failure. Safe to call from any thread.
   *
   * @param message why the upload failed
   */
  public void fail(String message) {
    status.postValue(new Status(Phase.FAILED, message));
  }

  /** Clears a finished state once the form has shown it, so it is not shown twice. */
  public void acknowledge() {
    status.setValue(new Status(Phase.IDLE, null));
  }
}
