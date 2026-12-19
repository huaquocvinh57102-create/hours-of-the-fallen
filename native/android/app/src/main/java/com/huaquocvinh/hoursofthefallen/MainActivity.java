package com.huaquocvinh.hoursofthefallen;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputFilter;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.InputStream;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static com.huaquocvinh.hoursofthefallen.T.tr;

/**
 * Hours of the Fallen, native Android. Screens drawn with plain views: the title, the table (hand, slots,
 * swap, Seal, reveal), the reveal told line by line, online play, the first lesson, the rules book and the
 * grimoire. Every rule question goes to GameCore; online, the server decides and GameCore turns its
 * messages into the same views. This class only shows the answers and collects the player's choices.
 */
public class MainActivity extends Activity implements Net.Listener {
    static final int BG = Color.rgb(13, 8, 6), INK = Color.rgb(232, 217, 181), GOLD = Color.rgb(226, 177, 60),
            DIM = Color.rgb(150, 132, 100), RED = Color.rgb(255, 140, 110), GREEN = Color.rgb(159, 224, 138), PANEL = Color.rgb(36, 24, 16);

    private GameCore core;
    private Sound sound;
    private Net net;
    private final Handler main = new Handler(Looper.getMainLooper());
    private JSONObject catalog;
    private JSONObject view;
    private int diff = 1;
    private Guide guide;

    // The player's plan for this turn, before the reveal.
    private static final class Slot { JSONObject card; int ab; int tgt; boolean seal; Slot(JSONObject c) { card = c; } }
    private final List<Slot> slots = new ArrayList<>();
    private JSONObject item, spirit;
    private int spAb;
    private boolean swapMode;
    private JSONArray slotCheck;

    // Online: what the server last said.
    private boolean online, waiting, opReady;
    private String opName = "", lobbyStatus = "", roomCode = "", rematch = "", opAway = "";
    private long deadlineAt;
    private TextView timerView;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        SharedPreferences prefs = getSharedPreferences("hotf", MODE_PRIVATE);
        T.lang = prefs.getString("lang", java.util.Locale.getDefault().getLanguage().equals("vi") ? "vi" : "en");
        sound = new Sound(this);
        net = new Net(this);
        startCore();
        main.post(tick);
    }

    @Override protected void onPause() { super.onPause(); sound.pause(); }
    @Override protected void onResume() { super.onResume(); sound.resume(); }

    @Override
    protected void onDestroy() {
        main.removeCallbacks(tick);
        net.close();
        if (core != null) core.close();
        sound.release();
        super.onDestroy();
    }

    @Override
    public void onBackPressed() {
        if (view != null && !"end".equals(view.optString("phase"))) askLeave(); else showTitle();
    }

    private void startCore() {
        if (core != null) core.close();
        core = new GameCore(getApplicationContext(), T.lang);
        showMessage(tr("Đang mở sách phép…", "Opening the grimoire…"));
        core.call("catalog", null, r -> { catalog = r; showTitle(); });
    }

    // ------------------------------------------------------------------ title

    private void showTitle() {
        view = null; guide = null; timerView = null; waiting = false; opReady = false; opAway = ""; lobbyAction = null;
        if (online) { net.close(); online = false; }
        sound.music("title");
        LinearLayout col = column();
        TextView title = text(catalog == null ? "Hours of the Fallen" : catalog.optString("title"), 30, GOLD);
        title.setGravity(Gravity.CENTER);
        col.addView(title);
        TextView sub = text(tr("Giờ Của Kẻ Sa Ngã", "Hours of the Fallen"), 16, DIM);
        sub.setGravity(Gravity.CENTER);
        col.addView(sub);
        space(col, 14);
        col.addView(button(tr("Học chơi (ván đầu có hướng dẫn)", "Learn to play (a guided first match)"), v -> newMatch(0, true)));
        col.addView(button(tr("Chơi trực tuyến với người khác", "Play online against a person"), v -> showLobby()));
        space(col, 10);
        col.addView(text(tr("Đấu với máy", "Play the computer"), 18, INK));
        JSONArray names = catalog == null ? null : catalog.optJSONArray("diff");
        JSONArray notes = catalog == null ? null : catalog.optJSONArray("diffNote");
        for (int i = 0; i < 4; i++) {
            final int d = i;
            String name = names != null ? names.optString(i) : String.valueOf(i + 1);
            String note = notes != null ? notes.optString(i) : "";
            col.addView(button(name + "\n" + note, v -> newMatch(d, false)));
        }
        space(col, 10);
        col.addView(button(tr("Sách luật", "Rules book"), v -> showRules()));
        col.addView(button(tr("Sách Grimoire: 72 con quỷ", "The Grimoire: all 72 demons"), v -> showGrimoire()));
        col.addView(button((sound.musicOn() ? tr("Nhạc: bật", "Music: on") : tr("Nhạc: tắt", "Music: off")), v -> { sound.setMusicOn(!sound.musicOn()); showTitle(); }));
        col.addView(button((sound.sfxOn() ? tr("Âm thanh: bật", "Sounds: on") : tr("Âm thanh: tắt", "Sounds: off")), v -> { sound.setSfxOn(!sound.sfxOn()); showTitle(); }));
        col.addView(button(T.lang.equals("vi") ? "English" : "Tiếng Việt", v -> {
            T.lang = T.lang.equals("vi") ? "en" : "vi";
            getSharedPreferences("hotf", MODE_PRIVATE).edit().putString("lang", T.lang).apply();
            startCore();
        }));
        show(col);
    }

    private void newMatch(int d, boolean tutorial) {
        online = false; waiting = false;
        showMessage(tr("Xáo bài…", "Shuffling…"));
        sound.play("shuffle");
        JSONObject a = new JSONObject();
        try { a.put("diff", d); a.put("seed", new SecureRandom().nextInt(Integer.MAX_VALUE - 1) + 1); a.put("tutorial", tutorial); } catch (JSONException ignored) { }
        core.call("newMatch", a, r -> {
            if (failed(r)) return;
            view = r; guide = tutorial ? Guide.start() : null; diff = d;
            clearPlan(); showTable();
        });
    }

    // ------------------------------------------------------------------ rules and grimoire

    private void showRules() {
        LinearLayout col = column();
        col.addView(text(tr("Sách luật", "Rules book"), 24, GOLD));
        JSONArray pages = catalog == null ? null : catalog.optJSONArray("rules");
        for (int p = 0; pages != null && p < pages.length(); p++) {
            JSONObject pg = pages.optJSONObject(p);
            LinearLayout box = panel();
            box.addView(text(pg.optString("title"), 17, GOLD));
            JSONArray table = pg.optJSONArray("table");
            for (int i = 0; table != null && i < table.length(); i++) box.addView(text(table.optJSONArray(i).optString(0) + ": " + table.optJSONArray(i).optString(1), 14, INK));
            JSONArray steps = pg.optJSONArray("steps");
            for (int i = 0; steps != null && i < steps.length(); i++) box.addView(text((i + 1) + ". " + steps.optString(i), 14, INK));
            JSONArray list = pg.optJSONArray("list");
            for (int i = 0; list != null && i < list.length(); i++) box.addView(text(list.optJSONArray(i).optString(0) + ": " + list.optJSONArray(i).optString(1), 14, INK));
            JSONArray lines = pg.optJSONArray("lines");
            for (int i = 0; lines != null && i < lines.length(); i++) box.addView(text("• " + lines.optString(i), 14, INK));
            col.addView(box);
        }
        space(col, 10);
        col.addView(button(tr("Về màn đầu", "Back to the title"), v -> showTitle()));
        show(col);
    }

    private void showGrimoire() {
        LinearLayout col = column();
        col.addView(text(tr("Sách Grimoire", "The Grimoire"), 24, GOLD));
        col.addView(text(tr("Chạm một con quỷ để đọc chuyện về nó.", "Tap a demon to read its tale."), 14, DIM));
        col.addView(button(tr("Về màn đầu", "Back to the title"), v -> showTitle()));
        JSONArray ds = catalog == null ? null : catalog.optJSONArray("demons");
        // three cards a row, each with its rank and hours under it
        android.util.DisplayMetrics dm = getResources().getDisplayMetrics();
        int cols = 3, w = Math.max(80, Math.round((dm.widthPixels / dm.density - 40) / cols - 8)); // in dp, kept fractional until the end
        LinearLayout row = null;
        for (int i = 0; ds != null && i < ds.length(); i++) {
            final JSONObject c = ds.optJSONObject(i);
            if (i % cols == 0) { row = new LinearLayout(this); row.setOrientation(LinearLayout.HORIZONTAL); col.addView(row); }
            row.addView(tile(cardImage(c), c.optString("rank") + " · " + c.optString("hours"), c.optInt("tier") == 3 ? GOLD : INK, w, v -> showCard(c), null));
        }
        show(col);
    }

    // ------------------------------------------------------------------ online lobby

    private String pendingAction, pendingCode;
    private String lobbyAction; // what the lobby is waiting on (quick, create, join), sent again after a dropped line

    private void showLobby() {
        online = true; view = null; timerView = null;
        sound.music("title");
        LinearLayout col = column();
        col.addView(text(tr("Chơi trực tuyến", "Play online"), 24, GOLD));
        col.addView(text(tr("Bạn đấu với một người thật qua máy chủ của game. Máy chủ chỉ giữ ván đang đánh, không lưu gì về bạn.",
                "You play a real person through the game's own server. The server keeps only the match in progress and stores nothing about you."), 14, DIM));
        SharedPreferences prefs = getSharedPreferences("hotf", MODE_PRIVATE);
        col.addView(text(tr("Tên của bạn", "Your name"), 14, INK));
        EditText name = edit(prefs.getString("name", ""), 20, false);
        col.addView(name);
        Runnable keepName = () -> prefs.edit().putString("name", name.getText().toString().trim()).apply();
        col.addView(button(tr("Ghép nhanh với người đang chờ", "Quick match with whoever is waiting"), v -> { keepName.run(); go("quick", null); }));
        col.addView(button(tr("Tạo phòng riêng (gửi mã cho bạn bè)", "Make a private room (send the code to a friend)"), v -> { keepName.run(); go("create", null); }));
        col.addView(text(tr("Mã phòng bạn bè gửi", "The room code your friend sent"), 14, INK));
        EditText code = edit("", 6, true);
        col.addView(code);
        col.addView(button(tr("Vào phòng", "Join the room"), v -> { keepName.run(); go("join", code.getText().toString().trim().toUpperCase()); }));
        if (!lobbyStatus.isEmpty()) col.addView(text(lobbyStatus, 15, GOLD));
        if (!roomCode.isEmpty()) col.addView(text(tr("Mã phòng của bạn: ", "Your room code: ") + roomCode, 22, GOLD));
        space(col, 10);
        col.addView(button(tr("Thôi, về màn đầu", "Never mind, back to the title"), v -> { net.send("cancel"); lobbyStatus = ""; roomCode = ""; lobbyAction = null; showTitle(); }));
        show(col);
    }

    private void go(String action, String code) {
        pendingAction = action; pendingCode = code;
        if (net.isOpen()) { afterWelcome(); return; }
        net.connect(getSharedPreferences("hotf", MODE_PRIVATE).getString("name", ""), T.lang);
    }

    private void afterWelcome() {
        String a = pendingAction; pendingAction = null;
        if (a == null) return;
        lobbyAction = a;
        JSONObject m = new JSONObject();
        try {
            m.put("t", a);
            if ("join".equals(a)) m.put("code", pendingCode);
        } catch (JSONException ignored) { }
        net.send(m);
        lobbyStatus = "quick".equals(a) ? tr("Đang chờ người chơi khác…", "Waiting for another player…") : "create".equals(a) ? tr("Đang tạo phòng…", "Making the room…") : tr("Đang vào phòng…", "Joining the room…");
        roomCode = "";
        showLobby();
    }

    @Override
    public void onStatus(String s) {
        if (!online) return;
        switch (s) {
            case "waking": lobbyStatus = tr("Đang đánh thức máy chủ, có khi mất một phút…", "Waking the server; this can take a minute…"); if (view == null) showLobby(); break;
            case "error": lobbyStatus = tr("Không kết nối được máy chủ. Kiểm tra mạng rồi thử lại.", "Couldn't reach the server. Check your connection and try again."); if (view == null) showLobby(); break;
            case "lost": if (view != null) toast(tr("Mất kết nối, đang nối lại…", "Connection lost, reconnecting…")); break;
            default: break;
        }
    }

    @Override
    public void onMessage(JSONObject m) {
        if (!online) return;
        switch (m.optString("t")) {
            case "welcome":
                if (m.optBoolean("inMatch")) break; // the server sends "resume" next
                if (view != null && !"end".equals(view.optString("phase"))) {
                    // the line came back but the match is gone (the server restarted, or the match ended meanwhile)
                    view = null; waiting = false; timerView = null;
                    lobbyStatus = tr("Trận vừa rồi không còn trên máy chủ. Bạn có thể ghép trận mới.", "That match is no longer on the server. You can start a new one.");
                    showLobby();
                } else {
                    // a dropped line takes us out of the queue and closes our room on the server: ask again
                    if (pendingAction == null && lobbyAction != null && view == null) pendingAction = lobbyAction;
                    afterWelcome();
                }
                break;
            case "queued": lobbyStatus = tr("Đang chờ người chơi khác…", "Waiting for another player…"); if (view == null) showLobby(); break;
            case "room": roomCode = m.optString("code"); lobbyStatus = tr("Gửi mã này cho bạn bè và chờ họ vào.", "Send this code to a friend and wait for them to join."); showLobby(); break;
            case "error": lobbyStatus = m.optString("msg"); if (view == null) { lobbyAction = null; showLobby(); } else toast(lobbyStatus); break;
            case "start": case "resume": {
                opName = m.optString("opName"); waiting = m.optBoolean("ready"); opReady = m.optBoolean("opReady"); rematch = ""; opAway = "";
                long ms = m.has("deadlineMs") ? m.optLong("deadlineMs") : m.optLong("turnSecs", 90) * 1000L;
                deadlineAt = System.currentTimeMillis() + ms;
                lobbyStatus = ""; roomCode = ""; lobbyAction = null;
                core.call("netStart", m, r -> {
                    if (failed(r)) return;
                    view = r; clearPlan(); restoreDraft(m.optJSONObject("draft")); syncDraft(); showTable();
                    if (!waiting) net.send("atplan");
                    sound.play("shuffle");
                });
                break;
            }
            case "hand": core.call("netHand", m, r -> { if (!failed(r)) { view = r; if (view.optInt("swaps") <= 0) swapMode = false; showTable(); } }); break;
            case "deadline": deadlineAt = System.currentTimeMillis() + m.optLong("ms"); break;
            case "opready": opReady = true; refreshTimer(); break;
            case "timeup": toast(tr("Hết giờ: bài trên bàn được lật như đang để.", "Time's up: your cards are revealed as they lie.")); waiting = true; break;
            case "opaway": opAway = tr("Đối thủ mất kết nối, đang chờ họ quay lại…", "Your opponent dropped out; waiting for them to come back…"); refreshTimer(); break;
            case "opback": opAway = ""; refreshTimer(); break;
            case "result":
                core.call("netResult", m, r -> {
                    if (failed(r)) return;
                    waiting = false; opReady = false;
                    deadlineAt = System.currentTimeMillis() + m.optLong("turnSecs", 90) * 1000L;
                    view = r.optJSONObject("view");
                    // the server's next turn starts now with no draft: send the plan as it will show (the familiar's ability)
                    if ("plan".equals(view.optString("phase"))) { clearPlan(); syncDraft(); }
                    showReveal(r);
                });
                break;
            case "end":
                core.call("netEnd", m, r -> {
                    if (failed(r)) return;
                    view = r;
                    String why = "surrender".equals(m.optString("reason")) ? tr("Một bên đã bỏ cuộc.", "One side gave up.") : tr("Một bên đã rời trận quá lâu.", "One side was gone too long.");
                    showEnd(why);
                });
                break;
            case "rematch": {
                String st = m.optString("state");
                rematch = "waiting".equals(st) ? tr("Đang chờ đối thủ đồng ý đấu lại…", "Waiting for your opponent to agree…")
                        : "opwants".equals(st) ? tr("Đối thủ muốn đấu lại.", "Your opponent wants a rematch.") : tr("Đối thủ đã rời đi.", "Your opponent has left.");
                if (view != null && "end".equals(view.optString("phase"))) showEnd(null);
                break;
            }
            default: break;
        }
    }

    // ------------------------------------------------------------------ the table

    private void clearPlan() {
        slots.clear(); item = null; spirit = null; swapMode = false; slotCheck = null;
        JSONObject sp = view.optJSONObject("me").optJSONObject("spirit"); spAb = sp == null ? 0 : sp.optInt("ab");
    }

    /** Back after a dropped line: lay the cards again the way the server still has them (restoreDraft() on the web). */
    private void restoreDraft(JSONObject d) {
        if (d == null) return;
        JSONArray hand = view.optJSONObject("me").optJSONArray("hand");
        java.util.Map<Integer, JSONObject> byUid = new java.util.HashMap<>();
        for (int i = 0; hand != null && i < hand.length(); i++) byUid.put(hand.optJSONObject(i).optInt("uid"), hand.optJSONObject(i));
        JSONArray ds = d.optJSONArray("slots");
        int max = view.optJSONObject("me").optInt("slots");
        for (int k = 0; ds != null && k < ds.length() && slots.size() < max; k++) {
            JSONObject x = ds.optJSONObject(k);
            JSONObject c = x == null ? null : byUid.remove(x.optInt("uid"));
            if (c == null) continue;
            Slot s = new Slot(c); s.ab = x.optInt("ab"); s.tgt = x.optInt("tgt"); s.seal = x.optBoolean("seal");
            slots.add(s);
        }
        if (!d.isNull("item")) item = byUid.remove(d.optInt("item", -1));
        if (!d.isNull("spirit")) spirit = byUid.remove(d.optInt("spirit", -1));
        if (d.has("spAb")) spAb = d.optInt("spAb");
        if (!slots.isEmpty()) core.call("check", planJson(), r -> { slotCheck = r.optJSONArray("slots"); showTable(); });
    }

    private Set<Integer> placedUids() {
        Set<Integer> s = new HashSet<>();
        for (Slot x : slots) s.add(x.card.optInt("uid"));
        if (item != null) s.add(item.optInt("uid"));
        if (spirit != null) s.add(spirit.optInt("uid"));
        return s;
    }

    private void showTable() {
        JSONObject me = view.optJSONObject("me"), op = view.optJSONObject("op");
        sound.music(view.optString("music", "day"));
        LinearLayout col = column();

        if (guide != null) col.addView(guidePanel());

        int hour = view.optInt("hour");
        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.addView(new ClockView(this, hour, view.optInt("nextHour")), new LinearLayout.LayoutParams(dp(72), dp(72)));
        LinearLayout hourText = new LinearLayout(this);
        hourText.setOrientation(LinearLayout.VERTICAL);
        hourText.setPadding(dp(10), 0, 0, 0);
        hourText.addView(text(hourName(hour) + " · " + tr("lượt ", "turn ") + view.optInt("turn"), 20, GOLD));
        hourText.addView(text(tr("Lượt sau: ", "Next turn: ") + view.optInt("nextHour") + tr(" giờ", ":00"), 13, DIM));
        JSONArray ranks = view.optJSONArray("ranksNow");
        StringBuilder rk = new StringBuilder();
        for (int i = 0; ranks != null && i < ranks.length(); i++) { rk.append(ranks.optString(i)).append(", "); }
        hourText.addView(text(tr("Giờ này gọi được: ", "Callable now: ") + rk + tr("Hoàng tử và Bá tước (mọi giờ)", "Princes and Earls (any hour)"), 13, DIM));
        top.addView(hourText, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        col.addView(top);
        col.addView(hpRow(tr("Bạn", "You"), me));
        col.addView(hpRow(online ? opName : tr("Địch", "Foe"), op));
        if (online) {
            timerView = text("", 14, GOLD);
            col.addView(timerView);
            refreshTimer();
        } else timerView = null;

        // the foe: what may be seen of it
        LinearLayout foe = panel();
        foe.addView(text(online ? opName : tr("Phe địch", "The foe"), 15, GOLD));
        foe.addView(text(tr("Trên tay ", "In hand: ") + op.optInt("handCount") + tr(" lá", " cards")
                + " · " + tr("Ô vật phẩm: ", "Item slot: ") + (op.optJSONArray("items").length() > 0 ? tr("có một lá úp", "one card face down") : tr("trống", "empty"))
                + " · " + (op.optInt("sealCd") > 0 ? tr("Ấn nghỉ ", "Seal rests ") + op.optInt("sealCd") + tr(" lượt", " turns") : tr("Ấn sẵn sàng", "Seal ready")), 14, INK));
        if (op.optJSONObject("spirit") != null) foe.addView(text(spiritLine(op.optJSONObject("spirit")), 14, INK));
        JSONArray seen = op.optJSONArray("shown");
        if (seen != null && seen.length() > 0) {
            foe.addView(text(tr("Bạn thấy trên tay địch:", "You can see in the foe's hand:"), 13, DIM));
            List<View> tiles = new ArrayList<>();
            for (int i = 0; i < seen.length(); i++) {
                final JSONObject c = seen.optJSONObject(i);
                tiles.add(tile(cardImage(c), c.optString("name"), INK, 84, v -> showCard(c), null));
            }
            foe.addView(strip(tiles));
        }
        col.addView(foe);

        // my side of the table
        LinearLayout mine = panel();
        mine.addView(text(tr("Bàn của bạn", "Your table") + " · " + (view.optBoolean("sealReady") ? tr("Ấn Solomon sẵn sàng", "Solomon's Seal ready")
                : tr("Ấn Solomon nghỉ ", "Solomon's Seal rests ") + me.optInt("sealCd") + tr(" lượt", " turns")), 15, GOLD));
        JSONArray items = me.optJSONArray("items");
        for (int i = 0; items != null && i < items.length(); i++) {
            JSONObject it = items.optJSONObject(i);
            mine.addView(text(it.optString("name") + (it.optBoolean("active") ? "" : tr(" (có hiệu lực từ lượt sau)", " (works from next turn)")), 14, INK));
        }
        JSONObject sp = me.optJSONObject("spirit");
        if (sp != null) mine.addView(text(spiritLine(sp), 14, INK));
        int n = me.optInt("slots");
        List<View> laid = new ArrayList<>();
        for (int k = 0; k < n; k++) {
            final int kk = k;
            if (k < slots.size()) {
                Slot s = slots.get(k);
                JSONObject a = s.card.optJSONArray("abil").optJSONObject(s.ab);
                String cap = a.optString("n") + (a.optBoolean("targeted") ? tr(" → ô ", " → slot ") + (s.tgt + 1) : "") + (s.seal ? " ✦" : "");
                laid.add(tile(cardImage(s.card), cap, s.seal ? GOLD : INK, 100, v -> cycleAbility(kk),
                        v -> { if (!waiting) { slots.remove(kk); sound.play("place", 0.5f); refreshCheck(); } return true; }));
            } else laid.add(tile(null, tr("Ô trống", "Empty slot"), DIM, 100, null, null));
        }
        if (item != null) laid.add(tile(cardImage(item), item.optString("name"), INK, 100, v -> { if (!waiting) { item = null; refreshCheck(); } }, null));
        mine.addView(strip(laid));
        if (!slots.isEmpty()) mine.addView(text(tr("Chạm lá trên bàn để đổi chiêu, giữ lâu để rút về tay.", "Tap a card on the table to change its ability; hold it to take it back."), 12, DIM));
        for (int k = 0; k < n; k++) {
            final int kk = k;
            if (k < slots.size()) {
                Slot s = slots.get(k);
                mine.addView(text(slotLabel(s, k), 13, INK));
                boolean canSeal = slotCheck != null && slotCheck.optJSONObject(k) != null && slotCheck.optJSONObject(k).optBoolean("sealable");
                if (view.optBoolean("sealReady") && (canSeal || s.seal)) {
                    mine.addView(button(s.seal ? tr("✦ Ấn Solomon đang giữ con này (chạm để bỏ)", "✦ Solomon's Seal binds this one (tap to let go)")
                            : tr("Dùng Ấn Solomon cho con này", "Use Solomon's Seal on this one"), v -> toggleSeal(kk)));
                }
            }
        }
        if (spirit != null) {
            Button b = button(tr("Tinh linh mới: ", "New familiar: ") + spirit.optString("name") + " · " + abilName(spirit, spAb) + tr("  (chạm đổi chiêu, giữ để rút về)", "  (tap to change, hold to take back)"),
                    v -> { if (!waiting) { spAb = (spAb + 1) % spirit.optJSONArray("abil").length(); syncDraft(); showTable(); } });
            b.setOnLongClickListener(v -> { if (!waiting) { spirit = null; spAb = sp == null ? 0 : sp.optInt("ab"); refreshCheck(); } return true; });
            mine.addView(b);
        } else if (sp != null) mine.addView(button(tr("Chiêu của tinh linh: ", "Familiar's ability: ") + abilName(sp, spAb), v -> { if (!waiting) { spAb = (spAb + 1) % sp.optJSONArray("abil").length(); syncDraft(); showTable(); } }));
        if (slotCheck != null) for (int i = 0; i < slotCheck.length() && i < slots.size(); i++) {
            JSONArray cond = slotCheck.optJSONObject(i).optJSONArray("cond");
            for (int j = 0; cond != null && j < cond.length(); j++) {
                JSONObject c = cond.optJSONObject(j);
                mine.addView(text((c.optBoolean("ok") ? "✓ " : "✗ ") + slots.get(i).card.optString("name") + ": " + c.optString("t"), 13, c.optBoolean("ok") ? GREEN : RED));
            }
        }
        col.addView(mine);

        // actions
        if (waiting) {
            col.addView(text(tr("Bạn đã xếp xong. Đang chờ ", "Your cards are down. Waiting for ") + opName + "…", 16, GOLD));
        } else {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            Button swap = button(swapMode ? tr("Thôi đổi", "Stop swapping") : tr("Đổi lá (còn ", "Swap (") + view.optInt("swaps") + tr(")", " left)"), v -> { swapMode = !swapMode && view.optInt("swaps") > 0; showTable(); });
            swap.setEnabled(view.optInt("swaps") > 0 || swapMode);
            Button go = button(tr("Lật bài", "Reveal"), v -> reveal());
            row.addView(swap, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            row.addView(go, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            col.addView(row);
        }

        // the hand
        col.addView(text(swapMode ? tr("Chạm một lá để đổi nó lấy lá mới", "Tap a card to swap it for a new one")
                : tr("Chạm lá để đặt ra bàn · giữ lâu để đọc kỹ", "Tap a card to lay it · hold to read it"), 14, DIM));
        JSONArray hand = me.optJSONArray("hand");
        Set<Integer> placed = placedUids();
        List<View> inHand = new ArrayList<>();
        for (int i = 0; hand != null && i < hand.length(); i++) {
            final JSONObject c = hand.optJSONObject(i);
            if (placed.contains(c.optInt("uid"))) continue;
            inHand.add(tile(cardImage(c), handCaption(c), handColor(c), 104, v -> tapHand(c), v -> { showCard(c); return true; }));
        }
        col.addView(strip(inHand));
        space(col, 12);
        col.addView(button(online ? tr("Bỏ cuộc", "Give up") : tr("Bỏ ván, về màn đầu", "Leave the match"), v -> askLeave()));
        show(col);
    }

    private LinearLayout guidePanel() {
        LinearLayout box = panel();
        Guide.Step st = guide.step();
        box.addView(text(st.text(), 15, INK));
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        if (st.wait == Guide.Wait.NONE) {
            Button next = button(st.last ? tr("Hiểu rồi", "Got it") : tr("Tiếp", "Next"), v -> guideNext());
            row.addView(next, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        }
        if (!st.last) {
            Button skip = button(tr("Bỏ hướng dẫn", "Skip the lesson"), v -> { guide = null; showTable(); });
            row.addView(skip, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        }
        box.addView(row);
        return box;
    }

    private void guideNext() {
        if (guide == null) return;
        sound.play("page", 0.6f);
        if (!guide.next()) { guide = null; showTable(); return; }
        String give = guide.step().give;
        if (give != null && !online) {
            JSONObject a = new JSONObject();
            try { a.put("kind", give); } catch (JSONException ignored) { }
            core.call("tutorialGive", a, r -> { if (!failed(r)) { view = r; refreshCheck(); } });
        } else showTable();
    }

    private void guideCheck(Guide.Wait happened) {
        if (guide != null && guide.step().wait == happened) guideNext();
    }

    private final Runnable tick = new Runnable() {
        @Override public void run() { refreshTimer(); main.postDelayed(this, 1000); }
    };

    private void refreshTimer() {
        if (timerView == null || !online || view == null) return;
        long left = Math.max(0, (deadlineAt - System.currentTimeMillis()) / 1000);
        String s = !opAway.isEmpty() ? opAway
                : (waiting ? "" : tr("Còn ", "") + left + tr(" giây để xếp bài", " seconds to lay your cards")) + (opReady ? tr(" · đối thủ đã xếp xong", " · your opponent is ready") : "");
        timerView.setText(s);
    }

    private void tapHand(JSONObject c) {
        if (waiting) return;
        if (swapMode) {
            JSONObject a = new JSONObject();
            try { a.put("uid", c.optInt("uid")); } catch (JSONException ignored) { }
            sound.play("shuffle", 0.6f);
            if (online) {
                try { a.put("t", "swap"); } catch (JSONException ignored) { }
                net.send(a); // the server swaps it and sends the new hand
                return;
            }
            core.call("swap", a, r -> { if (!failed(r)) { view = r; if (view.optInt("swaps") <= 0) swapMode = false; showTable(); } });
            return;
        }
        sound.play("place", 0.7f);
        switch (c.optString("kind")) {
            case "item": item = c; refreshCheck(); break;
            case "spirit": spirit = c; spAb = 0; refreshCheck(); break;
            default:
                if (slots.size() >= view.optJSONObject("me").optInt("slots")) { toast(tr("Hết ô quỷ. Giữ lâu một lá trên bàn để rút về.", "No free demon slot. Hold a card on the table to take it back.")); return; }
                slots.add(new Slot(c));
                refreshCheck();
                guideCheck(Guide.Wait.PLACED);
        }
    }

    private void cycleAbility(int k) {
        if (waiting) return;
        Slot s = slots.get(k);
        JSONArray ab = s.card.optJSONArray("abil");
        int foeSlots = view.optJSONObject("op").optInt("slots");
        boolean aimed = ab.optJSONObject(s.ab).optBoolean("targeted");
        if (aimed && s.tgt + 1 < foeSlots) s.tgt++;
        else { s.ab = (s.ab + 1) % ab.length(); s.tgt = 0; }
        refreshCheck();
    }

    private void toggleSeal(int k) {
        if (waiting) return;
        boolean on = !slots.get(k).seal;
        for (Slot s : slots) s.seal = false;
        slots.get(k).seal = on;
        if (on) sound.play("bell", 0.5f);
        refreshCheck();
    }

    private JSONObject planJson() {
        JSONObject a = new JSONObject();
        try {
            JSONArray arr = new JSONArray();
            for (Slot s : slots) {
                JSONObject o = new JSONObject();
                o.put("uid", s.card.optInt("uid")); o.put("ab", s.ab); o.put("tgt", s.tgt); o.put("seal", s.seal);
                arr.put(o);
            }
            a.put("slots", arr);
            if (item != null) a.put("item", item.optInt("uid"));
            if (spirit != null) a.put("spirit", spirit.optInt("uid"));
            a.put("spAb", spAb);
        } catch (JSONException ignored) { }
        return a;
    }

    /** Online: tell the server what lies on the table now, so a turn that runs out of time is revealed as laid. */
    private void syncDraft() {
        if (!online || waiting || view == null || !"plan".equals(view.optString("phase"))) return;
        core.call("netDraft", planJson(), d -> {
            if (d == null || d.has("error") || waiting) return;
            JSONObject m = new JSONObject();
            try { m.put("t", "draft"); m.put("d", d); } catch (JSONException ignored) { }
            net.send(m);
        });
    }

    private void refreshCheck() {
        syncDraft();
        if (slots.isEmpty()) { slotCheck = null; showTable(); return; }
        core.call("check", planJson(), r -> { slotCheck = r.optJSONArray("slots"); showTable(); });
    }

    private void reveal() {
        if (online) {
            core.call("netDraft", planJson(), d -> {
                if (failed(d)) return;
                JSONObject m = new JSONObject();
                try { m.put("t", "ready"); m.put("d", d); } catch (JSONException ignored) { }
                net.send(m);
                waiting = true; swapMode = false;
                sound.play("reveal", 0.6f);
                showTable();
            });
            return;
        }
        showMessage(tr("Lật bài…", "Revealing…"));
        core.call("reveal", planJson(), r -> {
            if (failed(r)) return;
            view = r.optJSONObject("view");
            showReveal(r);
        });
    }

    // ------------------------------------------------------------------ the reveal, line by line

    private Runnable revealStep;

    private void showReveal(JSONObject r) {
        timerView = null;
        sound.play("reveal");
        LinearLayout col = column();
        col.addView(text(tr("Lượt ", "Turn ") + r.optInt("turnPlayed") + tr(": lật bài", ": the reveal"), 20, GOLD));
        JSONArray plays = r.optJSONArray("plays");
        String[] who = { tr("Bạn gọi", "You call"), (online ? opName : tr("Địch", "The foe")) + tr(" gọi", " calls") };
        String king = null;
        for (int s = 0; s < 2; s++) {
            JSONArray p = plays.optJSONArray(s);
            StringBuilder sb = new StringBuilder(who[s]).append(": ");
            if (p.length() == 0) sb.append(tr("không ai", "no one"));
            for (int i = 0; i < p.length(); i++) {
                JSONObject x = p.optJSONObject(i);
                if (i > 0) sb.append(", ");
                sb.append(x.optString("name")).append(" (").append(abilName(x, x.optInt("ab"))).append(")");
                if (x.optBoolean("failed")) sb.append(tr(" · phản chủ!", " · turns on its caller!"));
                else if (x.optInt("tier") == 3 && king == null) king = x.optString("id");
            }
            col.addView(text(sb.toString(), 15, INK));
            List<View> shown = new ArrayList<>();
            for (int i = 0; i < p.length(); i++) {
                final JSONObject x = p.optJSONObject(i);
                shown.add(tile(cardImage(x), abilName(x, x.optInt("ab")) + (x.optBoolean("failed") ? tr(" · phản chủ", " · backlash") : ""),
                        x.optBoolean("failed") ? RED : INK, 84, v -> showCard(x), null));
            }
            if (!shown.isEmpty()) col.addView(strip(shown));
        }
        if (king != null) { sound.play("kingbell", 0.9f); sound.play("voice_" + king, 1f); }
        LinearLayout lines = column();
        lines.setPadding(0, 0, 0, 0);
        col.addView(lines);
        LinearLayout after = column();
        after.setPadding(0, 0, 0, 0);
        col.addView(after);
        final JSONArray log = r.optJSONArray("log");
        final int total = log == null ? 0 : log.length();
        final int[] at = { 0 };
        Button all = button(tr("Xem hết", "Show all"), null);
        after.addView(all);
        final Runnable finish = () -> {
            main.removeCallbacks(revealStep);
            while (at[0] < total) addLogLine(lines, log.optJSONObject(at[0]++), false);
            after.removeAllViews();
            revealDone(after);
        };
        all.setOnClickListener(v -> finish.run());
        show(col);
        revealStep = () -> {
            if (at[0] >= total) { finish.run(); return; }
            addLogLine(lines, log.optJSONObject(at[0]++), true);
            main.postDelayed(revealStep, 700);
        };
        main.postDelayed(revealStep, 600);
    }

    private void addLogLine(LinearLayout into, JSONObject e, boolean withSound) {
        LinearLayout line = panel();
        boolean mine = e.optInt("s") == 0;
        line.addView(text((mine ? tr("Bạn · ", "You · ") : (online ? opName : tr("Địch", "Foe")) + " · ") + e.optString("title"), 14, mine ? GOLD : RED));
        line.addView(text(e.optString("txt"), 14, INK));
        JSONArray hp = e.optJSONArray("hp");
        if (hp != null) line.addView(text(tr("Máu: bạn ", "HP: you ") + hp.optInt(0) + tr(", địch ", ", foe ") + hp.optInt(1), 12, DIM));
        into.addView(line);
        if (withSound) sound.play(e.optString("sfx"), 0.7f);
    }

    private void revealDone(LinearLayout after) {
        if ("end".equals(view.optString("phase"))) {
            after.addView(button(tr("Xem kết quả", "See the result"), v -> showEnd(null)));
            return;
        }
        after.addView(button(tr("Sang lượt sau", "Next turn"), v -> {
            clearPlan(); showTable();
            sound.play("bell", 0.5f);
            if (online) net.send("atplan");
            guideCheck(Guide.Wait.REVEALED);
        }));
    }

    private void showEnd(String why) {
        timerView = null;
        String res = view.optString("result");
        LinearLayout col = column();
        if (why != null) col.addView(text(why, 15, DIM));
        col.addView(text("win".equals(res) ? tr("Bạn thắng.", "You win.") : "lose".equals(res) ? tr("Bạn đã gục.", "You have fallen.") : tr("Cả hai cùng gục.", "Both of you fall."), 26, GOLD));
        if (rematch.isEmpty()) sound.play("win".equals(res) ? "win" : "lose");
        if (online) {
            if (!rematch.isEmpty()) col.addView(text(rematch, 15, INK));
            col.addView(button(tr("Đấu lại với người này", "Play this person again"), v -> net.send("rematch")));
        } else {
            col.addView(button(tr("Đánh ván mới", "New match"), v -> newMatch(diff, false)));
        }
        col.addView(button(tr("Về màn đầu", "Back to the title"), v -> showTitle()));
        show(col);
    }

    // ------------------------------------------------------------------ cards

    private void showCard(JSONObject c) {
        LinearLayout col = column();
        Bitmap art = cardImage(c);
        if (art == null) art = loadArt(c.optString("id"));
        if (art != null) {
            ImageView img = new ImageView(this);
            img.setImageBitmap(art);
            img.setAdjustViewBounds(true);
            col.addView(img, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(260)));
        }
        if (c.has("rank")) col.addView(text(c.optString("rank") + " · " + c.optString("hours"), 14, DIM));
        if (c.has("lore")) col.addView(text(c.optString("lore"), 14, INK));
        if (c.has("d")) col.addView(text(c.optString("d"), 14, INK));
        JSONArray ab = c.optJSONArray("abil");
        for (int i = 0; ab != null && i < ab.length(); i++) {
            JSONObject a = ab.optJSONObject(i);
            col.addView(text("• " + a.optString("n") + ": " + a.optString("d"), 14, INK));
        }
        JSONArray cond = c.optJSONArray("cond");
        for (int i = 0; cond != null && i < cond.length(); i++) {
            JSONObject x = cond.optJSONObject(i);
            col.addView(text((x.optBoolean("ok") ? "✓ " : "✗ ") + x.optString("t"), 14, x.optBoolean("ok") ? GREEN : RED));
        }
        if (c.has("tale") && !c.isNull("tale")) { space(col, 6); col.addView(text(c.optString("tale"), 14, DIM)); }
        ScrollView sv = new ScrollView(this);
        sv.addView(col);
        sound.play("page", 0.5f);
        new AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
                .setTitle(c.optString("name")).setView(sv).setPositiveButton(tr("Đóng", "Close"), null).show();
    }

    // ---- card faces: the same pictures the web game draws (native/render-cards.js), in assets/cards

    private final android.util.LruCache<String, Bitmap> faces = new android.util.LruCache<>(60);

    private Bitmap face(String file) {
        Bitmap b = faces.get(file);
        if (b != null) return b;
        try (InputStream in = getAssets().open("cards/" + file + ".jpg")) { b = BitmapFactory.decodeStream(in); }
        catch (Exception e) { return null; }
        if (b != null) faces.put(file, b);
        return b;
    }

    /** A card's face; a familiar's card carries its name, so it has one picture per language. */
    private Bitmap cardImage(JSONObject c) {
        String id = c.optString("id");
        return face(id.startsWith("sp_") ? id + "." + T.lang : id);
    }

    /** A card picture with a short line under it. No picture: an empty frame (a free slot). */
    private LinearLayout tile(Bitmap bm, String caption, int color, int wDp, View.OnClickListener on, View.OnLongClickListener onLong) {
        LinearLayout t = new LinearLayout(this);
        t.setOrientation(LinearLayout.VERTICAL);
        t.setGravity(Gravity.CENTER_HORIZONTAL);
        t.setPadding(dp(3), dp(3), dp(3), dp(3));
        View pic;
        if (bm != null) {
            ImageView img = new ImageView(this);
            img.setImageBitmap(bm);
            img.setScaleType(ImageView.ScaleType.FIT_CENTER);
            pic = img;
        } else {
            pic = new View(this);
            GradientDrawable g = new GradientDrawable();
            g.setColor(Color.rgb(24, 16, 10)); g.setCornerRadius(dp(8)); g.setStroke(dp(1), Color.rgb(90, 66, 40));
            pic.setBackground(g);
        }
        t.addView(pic, new LinearLayout.LayoutParams(dp(wDp), Math.round(dp(wDp) * 1.4f)));
        TextView cap = text(caption, 12, color);
        cap.setGravity(Gravity.CENTER_HORIZONTAL);
        cap.setMaxLines(2);
        t.addView(cap, new LinearLayout.LayoutParams(dp(wDp), ViewGroup.LayoutParams.WRAP_CONTENT));
        if (on != null) t.setOnClickListener(on);
        if (onLong != null) t.setOnLongClickListener(onLong);
        return t;
    }

    /** A row of cards that scrolls sideways when it doesn't fit. */
    private View strip(List<View> tiles) {
        android.widget.HorizontalScrollView sv = new android.widget.HorizontalScrollView(this);
        sv.setHorizontalScrollBarEnabled(false);
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        for (View v : tiles) row.addView(v);
        sv.addView(row);
        return sv;
    }

    private String handCaption(JSONObject c) {
        switch (c.optString("kind")) {
            case "demon": {
                JSONArray cond = c.optJSONArray("cond");
                boolean ok = true;
                for (int i = 0; cond != null && i < cond.length(); i++) ok &= cond.optJSONObject(i).optBoolean("ok");
                return (ok ? "✓ " : "✗ ") + c.optString("rank");
            }
            case "spirit": return tr("Tinh linh", "Familiar");
            default: return c.optString("name");
        }
    }

    private int handColor(JSONObject c) {
        if (!"demon".equals(c.optString("kind"))) return INK;
        JSONArray cond = c.optJSONArray("cond");
        for (int i = 0; cond != null && i < cond.length(); i++) if (!cond.optJSONObject(i).optBoolean("ok")) return RED;
        return GREEN;
    }

    /** "You 24/30" over a bar that empties as the side loses HP, then its statuses. */
    private LinearLayout hpRow(String who, JSONObject side) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(0, dp(4), 0, dp(2));
        int hp = Math.max(0, side.optInt("hp")), max = Math.max(1, side.optInt("maxHp"));
        box.addView(text(who + "  " + hp + "/" + max + statusLine(side), 15, INK));
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        GradientDrawable back = new GradientDrawable();
        back.setColor(Color.rgb(40, 22, 16)); back.setCornerRadius(dp(4)); back.setStroke(dp(1), Color.rgb(90, 66, 40));
        bar.setBackground(back);
        View fill = new View(this);
        GradientDrawable g = new GradientDrawable();
        g.setColor(hp * 3 <= max ? Color.rgb(196, 64, 44) : Color.rgb(176, 46, 38)); g.setCornerRadius(dp(4));
        fill.setBackground(g);
        bar.addView(fill, new LinearLayout.LayoutParams(0, dp(10), hp));
        bar.addView(new View(this), new LinearLayout.LayoutParams(0, dp(10), max - Math.min(hp, max)));
        box.addView(bar, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(10)));
        return box;
    }

    /** The 24-hour dial: day and night on the rim, a hand on the hour, a dot where the next turn falls. */
    static final class ClockView extends View {
        private final int hour, next;
        private final android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        ClockView(android.content.Context c, int hour, int next) { super(c); this.hour = hour; this.next = next; }
        private float ang(int h) { return (float) Math.toRadians(h * 15 - 90); } // 0h at the top, a full turn in 24 hours
        @Override protected void onDraw(android.graphics.Canvas cv) {
            float w = getWidth(), cx = w / 2, cy = getHeight() / 2f, r = Math.min(cx, cy) - 3;
            android.graphics.RectF box = new android.graphics.RectF(cx - r, cy - r, cx + r, cy + r);
            p.setStyle(android.graphics.Paint.Style.FILL);
            p.setColor(Color.rgb(28, 22, 40)); cv.drawCircle(cx, cy, r, p);
            p.setColor(Color.rgb(92, 70, 34)); cv.drawArc(box, 6 * 15 - 90, 12 * 15, true, p); // 6h to 18h: day
            p.setColor(BG); cv.drawCircle(cx, cy, r * 0.72f, p);
            p.setStyle(android.graphics.Paint.Style.STROKE); p.setStrokeWidth(2); p.setColor(Color.rgb(184, 137, 46));
            cv.drawCircle(cx, cy, r, p);
            for (int h = 0; h < 24; h += 3) {
                float a = ang(h), r0 = r * (h % 6 == 0 ? 0.78f : 0.86f);
                cv.drawLine(cx + (float) Math.cos(a) * r0, cy + (float) Math.sin(a) * r0, cx + (float) Math.cos(a) * r, cy + (float) Math.sin(a) * r, p);
            }
            p.setStrokeWidth(4); p.setColor(GOLD);
            float a = ang(hour);
            cv.drawLine(cx, cy, cx + (float) Math.cos(a) * r * 0.9f, cy + (float) Math.sin(a) * r * 0.9f, p);
            p.setStyle(android.graphics.Paint.Style.FILL);
            cv.drawCircle(cx, cy, 4, p);
            float b = ang(next);
            p.setColor(INK); cv.drawCircle(cx + (float) Math.cos(b) * r * 0.86f, cy + (float) Math.sin(b) * r * 0.86f, 4, p);
        }
    }

    private Bitmap loadArt(String id) {
        try (InputStream in = getAssets().open("art/" + id + ".jpg")) { return BitmapFactory.decodeStream(in); }
        catch (Exception e) { return null; }
    }

    private String slotLabel(Slot s, int k) {
        JSONObject a = s.card.optJSONArray("abil").optJSONObject(s.ab);
        String t = a.optBoolean("targeted") ? tr(" → ô địch ", " → foe slot ") + (s.tgt + 1) : "";
        return (k + 1) + ". " + s.card.optString("name") + " · " + a.optString("n") + t + ": " + a.optString("d");
    }

    private static String abilName(JSONObject card, int ab) {
        JSONArray a = card.optJSONArray("abil");
        return a == null || a.optJSONObject(ab) == null ? "" : a.optJSONObject(ab).optString("n");
    }

    private static String hourName(int h) {
        String part = h >= 5 && h < 11 ? tr("sáng", "morning") : h >= 11 && h < 13 ? tr("trưa", "noon") : h >= 13 && h < 18 ? tr("chiều", "afternoon") : tr("đêm", "night");
        return tr(h + " giờ " + part, h + ":00, " + part);
    }

    private static String spiritLine(JSONObject sp) {
        return tr("Tinh linh ", "Familiar: ") + sp.optString("name") + tr(", còn ", ", ") + sp.optInt("left") + tr(" lượt", " turns left");
    }

    private static String statusLine(JSONObject side) {
        JSONObject st = side.optJSONObject("st");
        if (st == null || st.length() == 0) return "";
        StringBuilder sb = new StringBuilder("  (");
        String[][] names = { { "wound", tr("Vết thương", "Wound") }, { "sick", tr("Bệnh", "Sick") }, { "courage", tr("Dũng cảm", "Courage") }, { "fear", tr("Sợ hãi", "Fear") } };
        boolean first = true;
        for (String[] n : names) {
            JSONObject s = st.optJSONObject(n[0]);
            if (s == null) continue;
            if (!first) sb.append(", ");
            sb.append(n[1]);
            int wait = s.optInt("wait"), left = s.optInt("left");
            sb.append(wait > 0 ? tr(" từ lượt sau", " from next turn") : " " + left + tr(" lượt", left == 1 ? " turn" : " turns"));
            first = false;
        }
        return sb.append(")").toString();
    }

    // ------------------------------------------------------------------ small helpers

    private boolean failed(JSONObject r) {
        if (r == null || !r.has("error")) return false;
        new AlertDialog.Builder(this).setTitle(tr("Có lỗi", "Something went wrong")).setMessage(r.optString("error"))
                .setPositiveButton(tr("Về màn đầu", "Back to the title"), (d, w) -> showTitle()).setCancelable(false).show();
        return true;
    }

    private void askLeave() {
        new AlertDialog.Builder(this).setMessage(online ? tr("Bỏ cuộc trận này? Đối thủ sẽ được tính thắng.", "Give up this match? Your opponent will be given the win.") : tr("Bỏ ván này?", "Leave this match?"))
                .setPositiveButton(online ? tr("Bỏ cuộc", "Give up") : tr("Bỏ ván", "Leave"), (d, w) -> { if (online) net.send("surrender"); showTitle(); })
                .setNegativeButton(tr("Ở lại", "Stay"), null).show();
    }

    private void toast(String s) { android.widget.Toast.makeText(this, s, android.widget.Toast.LENGTH_SHORT).show(); }

    private void showMessage(String s) {
        LinearLayout col = column();
        col.setGravity(Gravity.CENTER);
        col.addView(text(s, 18, DIM));
        show(col);
    }

    private void show(LinearLayout col) {
        if (revealStep != null) main.removeCallbacks(revealStep);
        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(BG);
        sv.setFillViewport(true);
        sv.addView(col);
        sv.setFitsSystemWindows(true);
        setContentView(sv);
    }

    private LinearLayout column() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setPadding(dp(16), dp(16), dp(16), dp(16));
        return l;
    }

    private LinearLayout panel() {
        LinearLayout l = column();
        l.setPadding(dp(12), dp(8), dp(12), dp(8));
        GradientDrawable g = new GradientDrawable();
        g.setColor(PANEL); g.setCornerRadius(dp(6)); g.setStroke(dp(1), Color.rgb(90, 66, 40));
        l.setBackground(g);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(8);
        l.setLayoutParams(lp);
        return l;
    }

    private TextView text(String s, int sp, int color) {
        TextView t = new TextView(this);
        t.setText(s); t.setTextSize(sp); t.setTextColor(color);
        t.setTypeface(Typeface.SERIF);
        t.setPadding(0, dp(2), 0, dp(2));
        return t;
    }

    private EditText edit(String value, int max, boolean caps) {
        EditText e = new EditText(this);
        e.setText(value); e.setTextColor(INK); e.setHintTextColor(DIM); e.setTypeface(Typeface.SERIF);
        e.setSingleLine(true);
        e.setFilters(new InputFilter[] { new InputFilter.LengthFilter(max) });
        e.setInputType(caps ? InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS : InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        return e;
    }

    private Button button(String s, View.OnClickListener on) {
        Button b = new Button(this);
        b.setText(s); b.setAllCaps(false); b.setTextColor(INK); b.setTypeface(Typeface.SERIF);
        GradientDrawable g = new GradientDrawable();
        g.setColor(Color.rgb(52, 34, 20)); g.setCornerRadius(dp(6)); g.setStroke(dp(1), Color.rgb(140, 100, 50));
        b.setBackground(g);
        if (on != null) b.setOnClickListener(on);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(6);
        b.setLayoutParams(lp);
        b.setMinHeight(dp(48));
        return b;
    }

    private void space(LinearLayout col, int h) { View v = new View(this); col.addView(v, new LinearLayout.LayoutParams(1, dp(h))); }

    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }
}
