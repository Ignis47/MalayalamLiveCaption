package com.malayalam.livecaption;

import android.util.Base64;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.IOException;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

public class LiveTranslator {

    private static final String API_KEY = "AQ.Ab8RN6Lr53jrZA6X9b3zHOdMm3OpLTKOHlZepM0N-1KZijKW_w";
    private static final String ENDPOINT = "https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash-lite:generateContent";

    private final OkHttpClient client = new OkHttpClient();

    public interface CallbackListener {
        void onMalayalamCaption(String malayalamText);
        void onError(String errorMessage);
    }

    public void translateAudioChunk(byte[] wavBytes, CallbackListener listener) {
        String base64Audio = Base64.encodeToString(wavBytes, Base64.NO_WRAP);

        String prompt = "Auto-detect the spoken language in this audio clip. "
                + "Translate directly into natural Malayalam subtitles. "
                + "Return ONLY the Malayalam subtitle line.";

        try {
            JSONObject inlineData = new JSONObject();
            inlineData.put("mimeType", "audio/wav");
            inlineData.put("data", base64Audio);

            JSONObject audioPart = new JSONObject();
            audioPart.put("inlineData", inlineData);

            JSONObject textPart = new JSONObject();
            textPart.put("text", prompt);

            JSONArray parts = new JSONArray();
            parts.put(audioPart);
            parts.put(textPart);

            JSONObject content = new JSONObject();
            content.put("parts", parts);

            JSONArray contents = new JSONArray();
            contents.put(content);

            JSONObject bodyJson = new JSONObject();
            bodyJson.put("contents", contents);

            RequestBody body = RequestBody.create(
                    bodyJson.toString(),
                    MediaType.get("application/json; charset=utf-8")
            );

            Request request = new Request.Builder()
                    .url(ENDPOINT)
                    .addHeader("x-goog-api-key", API_KEY)
                    .post(body)
                    .build();

            client.newCall(request).enqueue(new Callback() {
                @Override
                public void onFailure(Call call, IOException e) {
                    if (listener != null) {
                        listener.onError(e.getMessage());
                    }
                }

                @Override
                public void onResponse(Call call, Response response) throws IOException {
                    if (!response.isSuccessful()) {
                        String errBody = "";
                        try {
                            if (response.body() != null) {
                                errBody = response.body().string();
                            }
                        } catch (Exception ignored) {
                        }
                        if (listener != null) {
                            listener.onError("API error " + response.code() + ": " + errBody);
                        }
                        return;
                    }
                    try {
                        JSONObject resJson = new JSONObject(response.body().string());
                        String out = resJson.getJSONArray("candidates")
                                .getJSONObject(0)
                                .getJSONObject("content")
                                .getJSONArray("parts")
                                .getJSONObject(0)
                                .getString("text")
                                .trim();
                        if (listener != null) {
                            listener.onMalayalamCaption(out);
                        }
                    } catch (Exception ex) {
                        if (listener != null) {
                            listener.onError(ex.getMessage());
                        }
                    }
                }
            });
        } catch (Exception e) {
            if (listener != null) {
                listener.onError(e.getMessage());
            }
        }
    }
}
