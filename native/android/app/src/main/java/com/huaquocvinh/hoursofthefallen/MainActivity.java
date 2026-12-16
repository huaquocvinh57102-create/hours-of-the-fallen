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
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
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
 * Hours of the Fallen, native Android. Three screens drawn with plain views: the title (language and
 * difficulty), the table (hand, slots, swap, reveal) and the reveal (what both sides did, in order).
 * Every rule question goes to GameCore; this class only shows the answers and collects the choices.
 */
public class MainActivity extends Activity {
    static final int BG = Color.rgb(13, 8, 6), INK = Color.rgb(232, 217, 181), GOLD = Color.rgb(226, 177, 60),
            DIM = Color.rgb(150, 132, 100), RED = Color.rgb(255, 140, 110), GREEN = Color.rgb(159, 224, 138), PANEL = Color.rgb(36, 24, 16);

    private GameCore core;
    private JSONObject catalog;
    private JSONObject view;
    private int diff = 1;

    // The player's plan for this turn, before the reveal.
    private static final class Slot { JSONObject card; int ab; int tgt; boolean seal; Slot(JSONObject c) { card = c; } }
    private final List<Slot> slots = new ArrayList<>();
    private JSONObject item, spirit;
    private int spAb;
    private boolean swapMode;
    private JSONArray slotCheck;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        SharedPreferences prefs = getSharedPreferences("hotf", MODE_PRIVATE);
        T.lang = prefs.getString("lang", java.util.Locale.getDefault().getLanguage().equals("vi") ? "vi" : "en");
        startCore();
    }

    @Override
    protected void onDestroy() {
        if (core != null) core.close();
        super.onDestroy();
    }

    @Override
    public void onBackPressed() {
        if (view != null && "plan".equals(view.optString("phase"))) askLeave(); else showTitle();
    }

    private void startCore() {
        if (core != null) core.close();
        core = new GameCore(getApplicationContext(), T.lang);
        showMessage(tr("Đang mở sách phép…", "Opening the grimoire…"));
        core.call("catalog", null, r -> { catalog = r; showTitle(); });
    }

    // ------------------------------------------------------------------ title

    private void showTitle() {
        view = null;
        LinearLayout col = column();
        TextView title = text(catalog == null ? "Hours of the Fallen" : catalog.optString("title"), 30, GOLD);
        title.setGravity(Gravity.CENTER);
        col.addView(title);
        TextView sub = text(tr("Giờ Của Kẻ Sa Ngã", "Hours of the Fallen"), 16, DIM);
        sub.setGravity(Gravity.CENTER);
        col.addView(sub);
        space(col, 18);
        col.addView(text(tr("Chọn đối thủ", "Choose your opponent"), 18, INK));
        JSONArray names = catalog == null ? null : catalog.optJSONArray("diff");
        JSONArray notes = catalog == null ? null : catalog.optJSONArray("diffNote");
        for (int i = 0; i < 4; i++) {
            final int d = i;
            String name = names != null ? names.optString(i) : String.valueOf(i + 1);
            String note = notes != null ? notes.optString(i) : "";
            Button btn = button(name + "\n" + note, v -> { diff = d; newMatch(); });
            col.addView(btn);
        }
        space(col, 18);
        col.addView(button(T.lang.equals("vi") ? "English" : "Tiếng Việt", v -> {
            T.lang = T.lang.equals("vi") ? "en" : "vi";
            getSharedPreferences("hotf", MODE_PRIVATE).edit().putString("lang", T.lang).apply();
            startCore();
        }));
        show(col);
    }

    private void newMatch() {
        showMessage(tr("Xáo bài…", "Shuffling…"));
        JSONObject a = new JSONObject();
        try { a.put("diff", diff); a.put("seed", new SecureRandom().nextInt(Integer.MAX_VALUE - 1) + 1); } catch (JSONException ignored) { }
        core.call("newMatch", a, r -> { if (!failed(r)) { view = r; clearPlan(); showTable(); } });
    }

    // ------------------------------------------------------------------ the table

    private void clearPlan() { slots.clear(); item = null; spirit = null; swapMode = false; slotCheck = null; JSONObject sp = view.optJSONObject("me").optJSONObject("spirit"); spAb = sp == null ? 0 : sp.optInt("ab"); }

    private Set<Integer> placedUids() {
        Set<Integer> s = new HashSet<>();
        for (Slot x : slots) s.add(x.card.optInt("uid"));
        if (item != null) s.add(item.optInt("uid"));
        if (spirit != null) s.add(spirit.optInt("uid"));
        return s;
    }

    private void showTable() {
        JSONObject me = view.optJSONObject("me"), op = view.optJSONObject("op");
        LinearLayout col = column();

        col.addView(text(tr("Lượt ", "Turn ") + view.optInt("turn") + " · " + view.optInt("hour") + tr(" giờ", ":00"), 20, GOLD));
        col.addView(text(tr("Bạn ", "You ") + me.optInt("hp") + "/" + me.optInt("maxHp") + statusLine(me)
                + "     " + tr("Địch ", "Foe ") + op.optInt("hp") + "/" + op.optInt("maxHp") + statusLine(op), 16, INK));

        // the foe: what may be seen of it
        LinearLayout foe = panel();
        foe.addView(text(tr("Phe địch", "The foe"), 15, GOLD));
        foe.addView(text(tr("Trên tay ", "In hand: ") + op.optInt("handCount") + tr(" lá", " cards")
                + " · " + tr("Ô vật phẩm: ", "Item slot: ") + (op.optJSONArray("items").length() > 0 ? tr("có một lá úp", "one card face down") : tr("trống", "empty")), 14, INK));
        if (op.optJSONObject("spirit") != null) foe.addView(text(spiritLine(op.optJSONObject("spirit")), 14, INK));
        JSONArray seen = op.optJSONArray("shown");
        for (int i = 0; seen != null && i < seen.length(); i++) {
            final JSONObject c = seen.optJSONObject(i);
            foe.addView(cardButton(c, tr("Bạn thấy: ", "You see: "), v -> showCard(c)));
        }
        col.addView(foe);

        // my side of the table
        LinearLayout mine = panel();
        mine.addView(text(tr("Bàn của bạn", "Your table"), 15, GOLD));
        JSONArray items = me.optJSONArray("items");
        for (int i = 0; items != null && i < items.length(); i++) {
            JSONObject it = items.optJSONObject(i);
            mine.addView(text(it.optString("name") + (it.optBoolean("active") ? "" : tr(" (có hiệu lực từ lượt sau)", " (works from next turn)")), 14, INK));
        }
        JSONObject sp = me.optJSONObject("spirit");
        if (sp != null) mine.addView(text(spiritLine(sp), 14, INK));
        int n = me.optInt("slots");
        for (int k = 0; k < n; k++) {
            final int kk = k;
            if (k < slots.size()) {
                Slot s = slots.get(k);
                Button b = button(slotLabel(s, k), v -> cycleAbility(kk));
                b.setOnLongClickListener(v -> { slots.remove(kk); refreshCheck(); return true; });
                mine.addView(b);
                boolean canSeal = slotCheck != null && slotCheck.optJSONObject(k) != null && slotCheck.optJSONObject(k).optBoolean("sealable");
                if (view.optBoolean("sealReady") && (canSeal || s.seal)) {
                    mine.addView(button(s.seal ? tr("✦ Ấn Solomon đang giữ con này (bấm để bỏ)", "✦ Solomon's Seal binds this one (tap to let go)")
                            : tr("Dùng Ấn Solomon cho con này", "Use Solomon's Seal on this one"), v -> toggleSeal(kk)));
                }
            } else {
                mine.addView(text(tr("Ô quỷ ", "Demon slot ") + (k + 1) + tr(": trống", ": empty"), 14, DIM));
            }
        }
        if (item != null) mine.addView(button(tr("Vật phẩm: ", "Item: ") + item.optString("name") + tr("  (bấm để rút về)", "  (tap to take back)"), v -> { item = null; refreshCheck(); }));
        if (spirit != null) mine.addView(button(tr("Tinh linh mới: ", "New familiar: ") + spirit.optString("name") + " · " + abilName(spirit, spAb) + tr("  (bấm đổi chiêu, giữ để rút về)", "  (tap to change, hold to take back)"),
                v -> { spAb = (spAb + 1) % spirit.optJSONArray("abil").length(); showTable(); }));
        else if (sp != null) mine.addView(button(tr("Chiêu của tinh linh: ", "Familiar's ability: ") + abilName(sp, spAb), v -> { spAb = (spAb + 1) % sp.optJSONArray("abil").length(); showTable(); }));
        if (spirit != null) mine.getChildAt(mine.getChildCount() - 1).setOnLongClickListener(v -> { spirit = null; refreshCheck(); return true; });
        if (slotCheck != null) for (int i = 0; i < slotCheck.length(); i++) {
            JSONArray cond = slotCheck.optJSONObject(i).optJSONArray("cond");
            for (int j = 0; cond != null && j < cond.length(); j++) {
                JSONObject c = cond.optJSONObject(j);
                mine.addView(text((c.optBoolean("ok") ? "✓ " : "✗ ") + slots.get(i).card.optString("name") + ": " + c.optString("t"), 13, c.optBoolean("ok") ? GREEN : RED));
            }
        }
        col.addView(mine);

        // actions
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        Button swap = button(swapMode ? tr("Thôi đổi", "Stop swapping") : tr("Đổi lá (còn ", "Swap (") + view.optInt("swaps") + ")", v -> { swapMode = !swapMode && view.optInt("swaps") > 0; showTable(); });
        swap.setEnabled(view.optInt("swaps") > 0 || swapMode);
        Button go = button(tr("Lật bài", "Reveal"), v -> reveal());
        row.addView(swap, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        row.addView(go, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        col.addView(row);

        // the hand
        col.addView(text(swapMode ? tr("Bấm một lá để đổi nó lấy lá mới", "Tap a card to swap it for a new one")
                : tr("Bấm lá để đặt ra bàn · giữ lâu để xem kỹ", "Tap a card to lay it · hold to read it"), 14, DIM));
        JSONArray hand = me.optJSONArray("hand");
        Set<Integer> placed = placedUids();
        for (int i = 0; hand != null && i < hand.length(); i++) {
            final JSONObject c = hand.optJSONObject(i);
            if (placed.contains(c.optInt("uid"))) continue;
            Button b = cardButton(c, "", v -> tapHand(c));
            b.setOnLongClickListener(v -> { showCard(c); return true; });
            col.addView(b);
        }
        space(col, 12);
        col.addView(button(tr("Bỏ ván, về màn đầu", "Leave the match"), v -> askLeave()));
        show(col);
    }

    private void tapHand(JSONObject c) {
        if (swapMode) {
            JSONObject a = new JSONObject();
            try { a.put("uid", c.optInt("uid")); } catch (JSONException ignored) { }
            core.call("swap", a, r -> { if (!failed(r)) { view = r; swapMode = view.optInt("swaps") > 0 && swapMode; showTable(); } });
            return;
        }
        switch (c.optString("kind")) {
            case "item": item = c; refreshCheck(); break;
            case "spirit": spirit = c; spAb = 0; refreshCheck(); break;
            default:
                if (slots.size() >= view.optJSONObject("me").optInt("slots")) { toast(tr("Hết ô quỷ. Giữ lâu một lá trên bàn để rút về.", "No free demon slot. Hold a card on the table to take it back.")); return; }
                slots.add(new Slot(c));
                refreshCheck();
        }
    }

    private void cycleAbility(int k) {
        Slot s = slots.get(k);
        JSONArray ab = s.card.optJSONArray("abil");
        int foeSlots = view.optJSONObject("op").optInt("slots");
        boolean aimed = ab.optJSONObject(s.ab).optBoolean("targeted");
        if (aimed && s.tgt + 1 < foeSlots) s.tgt++;
        else { s.ab = (s.ab + 1) % ab.length(); s.tgt = 0; }
        refreshCheck();
    }

    private void toggleSeal(int k) {
        boolean on = !slots.get(k).seal;
        for (Slot s : slots) s.seal = false;
        slots.get(k).seal = on;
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

    private void refreshCheck() {
        if (slots.isEmpty()) { slotCheck = null; showTable(); return; }
        core.call("check", planJson(), r -> { slotCheck = r.optJSONArray("slots"); showTable(); });
    }

    private void reveal() {
        showMessage(tr("Lật bài…", "Revealing…"));
        core.call("reveal", planJson(), r -> {
            if (failed(r)) return;
            view = r.optJSONObject("view");
            showReveal(r);
        });
    }

    // ------------------------------------------------------------------ the reveal

    private void showReveal(JSONObject r) {
        LinearLayout col = column();
        col.addView(text(tr("Lượt ", "Turn ") + r.optInt("turnPlayed") + tr(": lật bài", ": the reveal"), 20, GOLD));
        JSONArray plays = r.optJSONArray("plays");
        String[] who = { tr("Bạn gọi", "You call"), tr("Địch gọi", "The foe calls") };
        for (int s = 0; s < 2; s++) {
            JSONArray p = plays.optJSONArray(s);
            StringBuilder sb = new StringBuilder(who[s]).append(": ");
            if (p.length() == 0) sb.append(tr("không ai", "no one"));
            for (int i = 0; i < p.length(); i++) {
                JSONObject x = p.optJSONObject(i);
                if (i > 0) sb.append(", ");
                sb.append(x.optString("name")).append(" (").append(abilName(x, x.optInt("ab"))).append(")");
                if (x.optBoolean("failed")) sb.append(tr(" · phản chủ!", " · turns on its caller!"));
            }
            col.addView(text(sb.toString(), 15, INK));
        }
        space(col, 8);
        JSONArray log = r.optJSONArray("log");
        for (int i = 0; log != null && i < log.length(); i++) {
            JSONObject e = log.optJSONObject(i);
            LinearLayout line = panel();
            line.addView(text((e.optInt("s") == 0 ? tr("Bạn · ", "You · ") : tr("Địch · ", "Foe · ")) + e.optString("title"), 14, e.optInt("s") == 0 ? GOLD : RED));
            line.addView(text(e.optString("txt"), 14, INK));
            JSONArray hp = e.optJSONArray("hp");
            if (hp != null) line.addView(text(tr("Máu: bạn ", "HP: you ") + hp.optInt(0) + tr(", địch ", ", foe ") + hp.optInt(1), 12, DIM));
            col.addView(line);
        }
        space(col, 8);
        if ("end".equals(view.optString("phase"))) {
            String res = view.optString("result");
            col.addView(text("win".equals(res) ? tr("Bạn thắng.", "You win.") : "lose".equals(res) ? tr("Bạn đã gục.", "You have fallen.") : tr("Cả hai cùng gục.", "Both of you fall."), 24, GOLD));
            col.addView(button(tr("Đánh ván mới", "New match"), v -> newMatch()));
            col.addView(button(tr("Về màn đầu", "Back to the title"), v -> showTitle()));
        } else {
            col.addView(button(tr("Sang lượt sau", "Next turn"), v -> { clearPlan(); showTable(); }));
        }
        show(col);
    }

    // ------------------------------------------------------------------ cards

    private Button cardButton(JSONObject c, String prefix, View.OnClickListener on) {
        StringBuilder sb = new StringBuilder(prefix).append(c.optString("name"));
        if ("demon".equals(c.optString("kind"))) {
            sb.append(" · ").append(c.optString("rank")).append(" · ").append(c.optString("hours"));
            JSONArray cond = c.optJSONArray("cond");
            if (cond != null) {
                boolean ok = true;
                for (int i = 0; i < cond.length(); i++) ok &= cond.optJSONObject(i).optBoolean("ok");
                sb.append(ok ? tr("  ✓ gọi được", "  ✓ can be called") : tr("  ✗ chưa đủ điều kiện", "  ✗ conditions not met"));
            }
        } else if ("spirit".equals(c.optString("kind"))) sb.append(tr(" · tinh linh", " · familiar"));
        else sb.append(tr(" · vật phẩm", " · item"));
        Button b = button(sb.toString(), on);
        b.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        int tier = c.optInt("tier");
        if (tier == 3) b.setTextColor(GOLD);
        return b;
    }

    private void showCard(JSONObject c) {
        LinearLayout col = column();
        Bitmap art = loadArt(c.optString("id"));
        if (art != null) {
            ImageView img = new ImageView(this);
            img.setImageBitmap(art);
            img.setAdjustViewBounds(true);
            col.addView(img, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(220)));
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
        ScrollView sv = new ScrollView(this);
        sv.addView(col);
        new AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog)
                .setTitle(c.optString("name")).setView(sv).setPositiveButton(tr("Đóng", "Close"), null).show();
    }

    private Bitmap loadArt(String id) {
        try (InputStream in = getAssets().open("art/" + id + ".jpg")) { return BitmapFactory.decodeStream(in); }
        catch (Exception e) { return null; }
    }

    private String slotLabel(Slot s, int k) {
        JSONObject a = s.card.optJSONArray("abil").optJSONObject(s.ab);
        String t = a.optBoolean("targeted") ? tr(" → ô địch ", " → foe slot ") + (s.tgt + 1) : "";
        return (k + 1) + ". " + s.card.optString("name") + " · " + a.optString("n") + t + "\n" + a.optString("d")
                + tr("\n(bấm đổi chiêu, giữ để rút về)", "\n(tap to change ability, hold to take back)");
    }

    private static String abilName(JSONObject card, int ab) {
        JSONArray a = card.optJSONArray("abil");
        return a == null || a.optJSONObject(ab) == null ? "" : a.optJSONObject(ab).optString("n");
    }

    private static String spiritLine(JSONObject sp) {
        return tr("Tinh linh ", "Familiar: ") + sp.optString("name") + tr(", còn ", ", ") + sp.optInt("left") + tr(" lượt", " turns left");
    }

    private static String statusLine(JSONObject side) {
        JSONObject st = side.optJSONObject("st");
        if (st == null || st.length() == 0) return "";
        StringBuilder sb = new StringBuilder(" (");
        String[][] names = { { "wound", tr("Vết thương", "Wound") }, { "sick", tr("Bệnh", "Sick") }, { "courage", tr("Dũng khí", "Courage") }, { "fear", tr("Sợ hãi", "Fear") } };
        boolean first = true;
        for (String[] n : names) if (st.has(n[0])) { if (!first) sb.append(", "); sb.append(n[1]); first = false; }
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
        new AlertDialog.Builder(this).setMessage(tr("Bỏ ván này?", "Leave this match?"))
                .setPositiveButton(tr("Bỏ ván", "Leave"), (d, w) -> showTitle())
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

    private Button button(String s, View.OnClickListener on) {
        Button b = new Button(this);
        b.setText(s); b.setAllCaps(false); b.setTextColor(INK); b.setTypeface(Typeface.SERIF);
        GradientDrawable g = new GradientDrawable();
        g.setColor(Color.rgb(52, 34, 20)); g.setCornerRadius(dp(6)); g.setStroke(dp(1), Color.rgb(140, 100, 50));
        b.setBackground(g);
        b.setOnClickListener(on);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(6);
        b.setLayoutParams(lp);
        b.setMinHeight(dp(48));
        return b;
    }

    private void space(LinearLayout col, int h) { View v = new View(this); col.addView(v, new LinearLayout.LayoutParams(1, dp(h))); }

    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }
}
