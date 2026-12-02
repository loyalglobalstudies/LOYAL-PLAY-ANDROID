package com.loyal.play;

import android.content.ContentValues;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;

import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Locale;
import java.util.UUID;

@CapacitorPlugin(name = "LoyalTts")
public class LoyalTtsPlugin extends Plugin {

    @PluginMethod
    public void synthesize(PluginCall call) {
        String text = call.getString("text");
        String filename = call.getString("filename", "LOYAL_HINDI_TEST.wav");

        if (text == null || text.trim().isEmpty()) {
            call.reject("Hindi text is required");
            return;
        }

        filename = filename.replaceAll("[^a-zA-Z0-9_.-]", "_");
        if (!filename.toLowerCase(Locale.ROOT).endsWith(".wav")) {
            filename += ".wav";
        }

        final String outputName = filename;
        final File temp = new File(getContext().getCacheDir(),
                "loyal_" + UUID.randomUUID() + ".wav");

        final TextToSpeech[] holder = new TextToSpeech[1];

        holder[0] = new TextToSpeech(getContext(), status -> {
            TextToSpeech engine = holder[0];

            if (status != TextToSpeech.SUCCESS || engine == null) {
                call.reject("TTS initialization failed");
                return;
            }

            int language = engine.setLanguage(Locale.forLanguageTag("hi-IN"));

            if (language == TextToSpeech.LANG_MISSING_DATA ||
                language == TextToSpeech.LANG_NOT_SUPPORTED) {
                engine.shutdown();
                call.reject("Hindi voice is not available");
                return;
            }

            engine.setSpeechRate(0.90f);

            String utteranceId = UUID.randomUUID().toString();

            engine.setOnUtteranceProgressListener(
                new UtteranceProgressListener() {
                    @Override
                    public void onStart(String id) {}

                    @Override
                    public void onDone(String id) {
                        getActivity().runOnUiThread(() -> {
                            try {
                                saveAudio(temp, outputName, call);
                            } finally {
                                engine.shutdown();
                            }
                        });
                    }

                    @Override
                    public void onError(String id) {
                        engine.shutdown();
                        temp.delete();
                        call.reject("Hindi audio generation failed");
                    }
                }
            );

            Bundle params = new Bundle();
            int result = engine.synthesizeToFile(
                    text, params, temp, utteranceId);

            if (result != TextToSpeech.SUCCESS) {
                engine.shutdown();
                temp.delete();
                call.reject("Could not start audio synthesis");
            }
        });
    }

    private void saveAudio(File source, String filename, PluginCall call) {
        Uri savedUri = null;

        try {
            if (!source.exists() || source.length() < 44) {
                throw new Exception("Generated WAV file is missing or empty");
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ContentValues values = new ContentValues();
                values.put(MediaStore.Audio.Media.DISPLAY_NAME, filename);
                values.put(MediaStore.Audio.Media.MIME_TYPE, "audio/wav");
                values.put(MediaStore.Audio.Media.RELATIVE_PATH,
                        Environment.DIRECTORY_MUSIC + "/LOYAL-POLITY-AUDIO");
                values.put(MediaStore.Audio.Media.IS_PENDING, 1);

                savedUri = getContext().getContentResolver().insert(
                        MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values);

                if (savedUri == null) {
                    throw new Exception("Could not create destination file");
                }

                try (InputStream in = new FileInputStream(source);
                     OutputStream out = getContext().getContentResolver()
                             .openOutputStream(savedUri)) {

                    if (out == null) throw new Exception("Output unavailable");

                    byte[] buffer = new byte[8192];
                    int count;
                    while ((count = in.read(buffer)) != -1) {
                        out.write(buffer, 0, count);
                    }
                }

                ContentValues done = new ContentValues();
                done.put(MediaStore.Audio.Media.IS_PENDING, 0);
                getContext().getContentResolver().update(
                        savedUri, done, null, null);

            } else {
                File folder = new File(
                        getContext().getExternalFilesDir(
                                Environment.DIRECTORY_MUSIC),
                        "LOYAL-POLITY-AUDIO");

                if (!folder.exists() && !folder.mkdirs()) {
                    throw new Exception("Could not create audio folder");
                }

                File destination = new File(folder, filename);

                try (InputStream in = new FileInputStream(source);
                     OutputStream out = new FileOutputStream(destination)) {

                    byte[] buffer = new byte[8192];
                    int count;
                    while ((count = in.read(buffer)) != -1) {
                        out.write(buffer, 0, count);
                    }
                }

                savedUri = Uri.fromFile(destination);
            }

            JSObject result = new JSObject();
            result.put("filename", filename);
            result.put("uri", savedUri.toString());
            result.put("folder", "Music/LOYAL-POLITY-AUDIO");
            result.put("bytes", source.length());
            call.resolve(result);

        } catch (Exception e) {
            if (savedUri != null) {
                getContext().getContentResolver().delete(
                        savedUri, null, null);
            }
            call.reject("WAV save failed: " + e.getMessage());
        } finally {
            source.delete();
        }
    }
}
