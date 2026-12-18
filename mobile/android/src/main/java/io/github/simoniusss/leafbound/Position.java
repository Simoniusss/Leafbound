package io.github.simoniusss.leafbound;

import org.json.*;

import java.time.Instant;

final class Position {
    static JSONObject write(int file, int page, int count, boolean pdf, long time)
            throws JSONException {
        JSONObject data =
                new JSONObject()
                        .put("fileId", file)
                        .put("kind", "text")
                        .put("editedAt", Instant.ofEpochMilli(time).toString())
                        .put(
                                "percentage",
                                pdf
                                        ? 100d * (page + 1) / count
                                        : count == 1 ? 100 : 100d * page / (count - 1));
        if (pdf) data.put("text", new JSONObject().put("page", page + 1));
        return data;
    }

    static int page(JSONObject data, int count, boolean pdf) {
        JSONObject text = data.optJSONObject("text");
        int exact = pdf && text != null ? text.optInt("page", 0) : 0;
        int estimated = (int) Math.round(data.optDouble("percentage", 0) * (count - 1) / 100);
        return Math.max(0, Math.min(count - 1, exact > 0 ? exact - 1 : estimated));
    }
}
