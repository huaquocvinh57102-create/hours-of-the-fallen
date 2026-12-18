package com.huaquocvinh.hoursofthefallen;

import static com.huaquocvinh.hoursofthefallen.T.tr;

/**
 * The first lesson: a match against the computer on Easy with a panel above the table that walks
 * through the first two turns (the web game's TUT, worded for this app's screens). Some steps wait
 * for the player to do the thing; the others move on with "Next".
 */
final class Guide {
    enum Wait { NONE, PLACED, REVEALED }

    static final class Step {
        final String vi, en; final Wait wait; final String give; final boolean last;
        Step(String vi, String en, Wait wait, String give, boolean last) { this.vi = vi; this.en = en; this.wait = wait; this.give = give; this.last = last; }
        String text() { return tr(vi, en); }
    }

    static final Step[] STEPS = {
        new Step("Đây là buổi học đầu tiên. Hai lượt đầu, khung này sẽ chỉ bạn từng việc. Sau đó bạn tự đánh tiếp với máy ở mức Dễ.",
                "This is your first lesson. For the first two turns this panel shows you what to do. After that you play the match out against the computer on Easy.", Wait.NONE, null, false),
        new Step("Dòng trên cùng là giờ hiện tại. Mỗi con quỷ chỉ chịu đến trong khung giờ của tước vị nó, và dòng ngay dưới cho biết lúc này tước vị nào gọi được. Hết mỗi lượt, đồng hồ chạy thêm vài tiếng.",
                "The top line is the hour. Each demon comes only in the hours of its rank, and the line below says which ranks can be called right now. After every turn the clock moves on a few hours.", Wait.NONE, null, false),
        new Step("Mỗi bên có 30 máu. Ai về 0 trước thì thua; cả hai cùng về 0 trong một lượt là hòa.",
                "Each side has 30 HP. Whoever reaches 0 first loses; if both reach 0 in the same turn, it's a draw.", Wait.NONE, null, false),
        new Step("Kéo xuống phần bài trên tay. Lá có dấu ✓ là quỷ gọi được ngay. Chạm một lá như thế để đặt nó lên bàn.",
                "Scroll down to your hand. A card marked ✓ is a demon you can call right now. Tap one to lay it on the table.", Wait.PLACED, null, false),
        new Step("Quỷ đã nằm trên bàn. Mỗi con có vài chiêu: đánh, chặn đòn, hồi máu, gieo bệnh. Chạm vào nó trên bàn để đổi chiêu, giữ lâu để rút về tay.",
                "Your demon is on the table. Each one has a few abilities: strike, block, heal, spread sickness. Tap it on the table to change ability, or hold it to take it back.", Wait.NONE, null, false),
        new Step("Mỗi lượt bạn đặt được 2 quỷ. Đối thủ xếp bài cùng lúc với bạn, rồi hai bên lật cùng nhau. Xong thì chạm Lật bài.",
                "You may lay 2 demons a turn. Your opponent lays cards at the same time, then both sides reveal together. Tap Reveal when you're ready.", Wait.REVEALED, null, false),
        new Step("Lá có dấu ✗ là quỷ chưa đủ điều kiện, thường vì đang ngoài giờ. Ấn Solomon cho gọi một con ngoài giờ như thể đúng giờ, các điều kiện khác vẫn phải đủ. Đặt nó lên bàn rồi chạm nút Ấn Solomon hiện bên dưới.",
                "A card marked ✗ doesn't meet its conditions yet, usually because it's out of its hours. Solomon's Seal lets you call one out of its hours as if it were in them; its other conditions still apply. Lay it on the table, then tap the Solomon's Seal button that appears under it.", Wait.NONE, "seal", false),
        new Step("Giữ lâu một lá để đọc kỹ: chuyện về con quỷ, các chiêu và điều kiện gọi. Gọi khi chưa đủ điều kiện thì quỷ phản chủ, quay sang đánh chính bạn.",
                "Hold a card to read it: the demon's tale, its abilities and what it takes to call it. Call it without those and it turns on you.", Wait.NONE, null, false),
        new Step("Vật phẩm (Ấn đeo ngực, Lễ vật, Tam giác, Nhẫn phép) đặt vào ô riêng và có tác dụng từ lượt sau. Nhiều quỷ lớn và các Vua chỉ chịu đến khi trên bàn có vật phẩm của chúng.",
                "Items (Lamen, Offering, Triangle, Magic ring) go in their own slot and work from next turn. Many greater demons, and all the Kings, come only when their item is on the table.", Wait.NONE, null, false),
        new Step("Có quỷ biết Gọi tinh linh: một lá tinh linh vào tay bạn. Đặt nó ra, nó ở lại 3 lượt và mỗi lượt giúp bạn một chiêu.",
                "Some demons can Summon a familiar: a familiar card comes to your hand. Lay it down and it stays 3 turns, helping you with one ability each turn.", Wait.NONE, null, false),
        new Step("Trên tay không có lá nào dùng được? Chạm Đổi lá rồi chọn lá muốn trả về bộ bài. Mỗi lượt đổi được 2 lá.",
                "Nothing you can use? Tap Swap, then pick the cards to send back to the deck. You can swap 2 cards a turn.", Wait.NONE, null, false),
        new Step("Vậy là đủ để bắt đầu. Bạn tự đánh tiếp đến hết trận. Sách luật luôn có ở màn hình đầu.",
                "That's enough to begin. Play the match out on your own. The rules book is always on the title screen.", Wait.NONE, null, true),
    };

    int i;
    Step step() { return STEPS[i]; }
    boolean next() { if (STEPS[i].last) return false; i++; return true; }

    private Guide() { }
    static Guide start() { return new Guide(); }
}
