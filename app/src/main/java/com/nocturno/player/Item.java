package com.nocturno.player;

import org.json.JSONException;
import org.json.JSONObject;

/** Algo reproducible: un episodio, una emisora o un archivo. */
public class Item {
    public String title = "", sub = "", url = "";
    public boolean live;

    public Item() {}

    public Item(String title, String sub, String url, boolean live) {
        this.title = title;
        this.sub = sub;
        this.url = url;
        this.live = live;
    }

    public JSONObject toJson() {
        JSONObject o = new JSONObject();
        try {
            o.put("t", title).put("s", sub).put("u", url).put("l", live);
        } catch (JSONException ignored) {
        }
        return o;
    }

    public static Item fromJson(JSONObject o) {
        return new Item(o.optString("t"), o.optString("s"), o.optString("u"), o.optBoolean("l"));
    }
}
