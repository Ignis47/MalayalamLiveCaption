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
