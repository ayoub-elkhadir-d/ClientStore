package com.client.mystore.update;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/**
 * Persistent storage for mandatory application update state using Android {@link SharedPreferences}.
 *
 * <p>Guarantees:
 * <ul>
 *     <li>Uses synchronous {@code commit()} so update state is written to disk BEFORE showing
 *     {@code MandatoryUpdateActivity}, surviving process termination and device restart.</li>
 *     <li>Never decreases {@code required_version_code}: if a later remote response contains a
 *     lower version, the highest outstanding required version is preserved until installed.</li>
 *     <li>Never trusts the {@code update_required} boolean alone without comparing against the
 *     currently installed {@code versionCode}.</li>
 * </ul>
 * </p>
 *
 * <p>Honest security limitation: SharedPreferences is application-private storage, but it is not
 * tamper-proof on rooted devices or against modified/repackaged APKs.</p>
 */
public class UpdatePreferences {

    public static final String PREF_NAME = "mystore_mandatory_update";

    public static final String KEY_UPDATE_REQUIRED = "update_required";
    public static final String KEY_REQUIRED_VERSION_CODE = "required_version_code";
    public static final String KEY_REQUIRED_VERSION_NAME = "required_version_name";
    public static final String KEY_REQUIRED_APK_URL = "required_apk_url";
    public static final String KEY_REQUIRED_APK_SHA256 = "required_apk_sha256";
    public static final String KEY_REQUIRED_RELEASE_NOTES = "required_release_notes";

    public static final class StoredUpdateState {
        private final boolean updateRequired;
        private final long requiredVersionCode;
        private final String requiredVersionName;
        private final String requiredApkUrl;
        private final String requiredApkSha256;
        private final String requiredReleaseNotes;

        public StoredUpdateState(
                boolean updateRequired,
                long requiredVersionCode,
                String requiredVersionName,
                String requiredApkUrl,
                String requiredApkSha256,
                String requiredReleaseNotes
        ) {
            this.updateRequired = updateRequired;
            this.requiredVersionCode = Math.max(0L, requiredVersionCode);
            this.requiredVersionName = requiredVersionName != null ? requiredVersionName.trim() : "";
            this.requiredApkUrl = requiredApkUrl != null ? requiredApkUrl.trim() : "";
            this.requiredApkSha256 = UpdateMetadata.normalizeSha256(requiredApkSha256);
            this.requiredReleaseNotes = requiredReleaseNotes != null ? requiredReleaseNotes.trim() : "";
        }

        public boolean isUpdateRequiredFlag() {
            return updateRequired;
        }

        public long getRequiredVersionCode() {
            return requiredVersionCode;
        }

        @NonNull
        public String getRequiredVersionName() {
            return requiredVersionName;
        }

        @NonNull
        public String getRequiredApkUrl() {
            return requiredApkUrl;
        }

        @NonNull
        public String getRequiredApkSha256() {
            return requiredApkSha256;
        }

        @NonNull
        public String getRequiredReleaseNotes() {
            return requiredReleaseNotes;
        }

        /**
         * Evaluates whether an update is genuinely pending for the given installed versionCode.
         * Never trusts {@code update_required} without verifying {@code requiredVersionCode > installedVersionCode}.
         */
        public boolean isPendingForInstalledVersion(long installedVersionCode) {
            return requiredVersionCode > installedVersionCode
                    && (updateRequired || requiredVersionCode > 0L);
        }
    }

    /**
     * Abstraction allowing deterministic JVM unit tests without Android Robolectric.
     */
    public interface Storage {
        @NonNull
        StoredUpdateState load();

        void save(@NonNull StoredUpdateState state);

        void clear();
    }

    private final Storage storage;
    private final Object lock = new Object();

    public UpdatePreferences(@NonNull Context context) {
        this(new SharedPreferencesStorage(context.getApplicationContext()));
    }

    UpdatePreferences(@NonNull Storage storage) {
        this.storage = storage;
    }

    @NonNull
    public StoredUpdateState loadState() {
        synchronized (lock) {
            return storage.load();
        }
    }

    /**
     * Persists a detected mandatory update synchronously while strictly preserving the highest
     * outstanding {@code required_version_code}.
     *
     * @return the effective persisted state after applying the highest-version invariant.
     */
    @NonNull
    public StoredUpdateState recordMandatoryUpdate(@NonNull UpdateMetadata incoming) {
        synchronized (lock) {
            StoredUpdateState current = storage.load();
            if (current.getRequiredVersionCode() > incoming.getLatestVersionCode()) {
                // Never decrease the stored required versionCode
                StoredUpdateState preserved = new StoredUpdateState(
                        true,
                        current.getRequiredVersionCode(),
                        current.getRequiredVersionName(),
                        current.getRequiredApkUrl(),
                        current.getRequiredApkSha256(),
                        current.getRequiredReleaseNotes()
                );
                if (!current.isUpdateRequiredFlag()) {
                    storage.save(preserved);
                }
                return preserved;
            }

            StoredUpdateState updated = new StoredUpdateState(
                    true,
                    incoming.getLatestVersionCode(),
                    incoming.getLatestVersionName(),
                    incoming.getApkUrl(),
                    incoming.getSha256(),
                    incoming.getReleaseNotes()
            );
            storage.save(updated);
            return updated;
        }
    }

    /**
     * Clears persisted mandatory update state. Should ONLY be invoked once the installed
     * {@code versionCode} is confirmed to be greater than or equal to {@code required_version_code}.
     */
    public void clearMandatoryUpdate() {
        synchronized (lock) {
            storage.clear();
        }
    }

    /**
     * Reconciles stored state against the currently installed application versionCode.
     *
     * @return {@code true} if an outdated pending state was cleared because the installed version
     * now meets or exceeds {@code required_version_code}.
     */
    public boolean clearIfSatisfiedByInstalledVersion(long installedVersionCode) {
        synchronized (lock) {
            StoredUpdateState state = storage.load();
            boolean hasAnyStoredState = state.isUpdateRequiredFlag() || state.getRequiredVersionCode() > 0L;
            if (!hasAnyStoredState) {
                return false;
            }
            if (state.getRequiredVersionCode() <= installedVersionCode) {
                storage.clear();
                return true;
            }
            if (!state.isUpdateRequiredFlag()) {
                storage.save(new StoredUpdateState(
                        true,
                        state.getRequiredVersionCode(),
                        state.getRequiredVersionName(),
                        state.getRequiredApkUrl(),
                        state.getRequiredApkSha256(),
                        state.getRequiredReleaseNotes()
                ));
            }
            return false;
        }
    }

    @Nullable
    public StoredUpdateState getPendingUpdate(long installedVersionCode) {
        synchronized (lock) {
            StoredUpdateState state = storage.load();
            if (state.isPendingForInstalledVersion(installedVersionCode)) {
                return state;
            }
            return null;
        }
    }

    private static final class SharedPreferencesStorage implements Storage {
        private final SharedPreferences prefs;

        SharedPreferencesStorage(Context appContext) {
            this.prefs = appContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        }

        @NonNull
        @Override
        public StoredUpdateState load() {
            return new StoredUpdateState(
                    prefs.getBoolean(KEY_UPDATE_REQUIRED, false),
                    prefs.getLong(KEY_REQUIRED_VERSION_CODE, 0L),
                    prefs.getString(KEY_REQUIRED_VERSION_NAME, ""),
                    prefs.getString(KEY_REQUIRED_APK_URL, ""),
                    prefs.getString(KEY_REQUIRED_APK_SHA256, ""),
                    prefs.getString(KEY_REQUIRED_RELEASE_NOTES, "")
            );
        }

        @Override
        public void save(@NonNull StoredUpdateState state) {
            prefs.edit()
                    .putBoolean(KEY_UPDATE_REQUIRED, state.isUpdateRequiredFlag())
                    .putLong(KEY_REQUIRED_VERSION_CODE, state.getRequiredVersionCode())
                    .putString(KEY_REQUIRED_VERSION_NAME, state.getRequiredVersionName())
                    .putString(KEY_REQUIRED_APK_URL, state.getRequiredApkUrl())
                    .putString(KEY_REQUIRED_APK_SHA256, state.getRequiredApkSha256())
                    .putString(KEY_REQUIRED_RELEASE_NOTES, state.getRequiredReleaseNotes())
                    .commit();
        }

        @Override
        public void clear() {
            prefs.edit()
                    .putBoolean(KEY_UPDATE_REQUIRED, false)
                    .remove(KEY_REQUIRED_VERSION_CODE)
                    .remove(KEY_REQUIRED_VERSION_NAME)
                    .remove(KEY_REQUIRED_APK_URL)
                    .remove(KEY_REQUIRED_APK_SHA256)
                    .remove(KEY_REQUIRED_RELEASE_NOTES)
                    .commit();
        }
    }
}
