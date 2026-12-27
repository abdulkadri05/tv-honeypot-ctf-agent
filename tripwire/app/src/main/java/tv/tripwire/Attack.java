package tv.tripwire;

import org.json.JSONException;
import org.json.JSONObject;

final class Attack {
    final long time;
    final String source;
    final String service;
    final String detail;
    final String technique;
    final String tactic;
    final int severity;

    Attack(long time, String source, String service, String detail, String technique, String tactic, int severity) {
        this.time = time;
        this.source = source;
        this.service = service;
        this.detail = detail;
        this.technique = technique;
        this.tactic = tactic;
        this.severity = severity;
    }

    String toJson() {
        try {
            return new JSONObject()
                .put("time", time).put("source", source).put("service", service)
                .put("detail", detail).put("technique", technique).put("tactic", tactic)
                .put("severity", severity).toString();
        } catch (JSONException e) {
            return "{}";
        }
    }
}
