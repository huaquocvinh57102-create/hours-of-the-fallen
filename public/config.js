// PROTOTYPE - NOT FOR PRODUCTION
// Question: Lật bài cùng lúc với điều kiện triệu hồi theo giờ có tạo ra những ván đấu đoán ý căng thẳng không?
// Date: 2026-12-13
// Every tuning value lives here, each with value, min, max and step. The game reads them live
// through tune.<name> (index.html); the tweak panel, an add-on, writes them back here.
window.CONFIG = {
  seed: 0, // every gameplay random call reads rng(), seeded from this (or ?seed= in the address); 0 = a fresh shuffle every match
  volume: { value: 0.5, min: 0, max: 1, step: 0.05 },
  musicVolume: { value: 0.6, min: 0, max: 1, step: 0.05 },   // nhạc nền màn hình chờ và trong trận
  musicLowHp: { value: 10, min: 0, max: 30, step: 1 },       // một bên còn từ chừng này máu trở xuống: chuyển sang nhạc cao trào

  // ---- The duel ----
  startHp: { value: 30, min: 10, max: 60, step: 1 },        // máu đầu ván, mỗi bên
  handSize: { value: 5, min: 3, max: 7, step: 1 },          // số lá trên tay đầu ván
  drawPerTurn: { value: 2, min: 0, max: 3, step: 1 },       // số lá rút mỗi khi sang lượt mới
  baseSlots: { value: 2, min: 1, max: 3, step: 1 },         // số ô quỷ mỗi lượt
  maxItems: { value: 1, min: 1, max: 1, step: 1 },          // ô vật phẩm trên bàn: một ô, đối thủ không thấy bên trong
  swapsPerTurn: { value: 2, min: 0, max: 4, step: 1 },      // số lần đổi lá mỗi lượt
  sealCooldown: { value: 3, min: 1, max: 8, step: 1 },      // Ấn Solomon: dùng xong nghỉ chừng này lượt (cho một quỷ gọi ngoài giờ)
  itemCopies: { value: 2, min: 1, max: 3, step: 1 },        // bộ bài chung: 72 quỷ (mỗi con một lá) + bộ 10 vật phẩm nhân chừng này lần

  // ---- The clock ----
  startHour: { value: 8, min: 0, max: 22, step: 2 },        // giờ đầu ván
  hourStep: { value: 2, min: 1, max: 4, step: 1 },          // giờ trôi mỗi lượt

  // ---- Backlash (phản chủ), by tier I / II / III, in HP ----
  backlash1: { value: 3, min: 0, max: 10, step: 1 },
  backlash2: { value: 5, min: 0, max: 12, step: 1 },
  backlash3: { value: 7, min: 0, max: 15, step: 1 },
  backlashAndras: { value: 8, min: 0, max: 15, step: 1 },

  // ---- Statuses and familiars, in turns ----
  courageTurns: { value: 2, min: 1, max: 5, step: 1 },      // Dũng cảm / Sợ hãi kéo dài
  spiritTurns: { value: 3, min: 1, max: 6, step: 1 },       // tinh linh ở lại
  wSpiritCommon: { value: 18, min: 0, max: 40, step: 1 },   // tỉ lệ % mỗi tinh linh thường (4 loại)
  wSpiritRare: { value: 8, min: 0, max: 30, step: 1 },      // tỉ lệ % mỗi tinh linh hiếm (3 loại)
  wSpiritVoid: { value: 4, min: 0, max: 20, step: 1 },      // tỉ lệ % Linh Không

  // ---- Pace of the reveal, in seconds ----
  revealTime: { value: 0.8, min: 0.2, max: 2, step: 0.1 },  // lật bài
  effectTime: { value: 1.3, min: 0.3, max: 3, step: 0.1 },  // mỗi chiêu hiện lớn bao lâu
  aiThinkTime: { value: 0.6, min: 0, max: 2, step: 0.1 },   // máy "suy nghĩ" trước khi úp bài

  // ---- The AI, by difficulty (Dễ / Vừa / Khó / Siêu Khó) ----
  // The machine never sees hidden cards: it imagines the opponent's hand ("worlds") from the cards it
  // cannot see, guesses the opponent's best replies in each, and picks what does best across them.
  recklessEasy: { value: 0.03, min: 0, max: 1, step: 0.01 },  // Dễ: xác suất mỗi lượt lỡ gọi một quỷ thiếu điều kiện (chỉ ở mức Dễ)
  aiEasyTop: { value: 4, min: 1, max: 8, step: 1 },           // Dễ: chọn ngẫu nhiên trong chừng này nước đi tốt nhất
  aiEasyOne: { value: 0.35, min: 0, max: 1, step: 0.05 },     // Dễ: xác suất chỉ gọi một quỷ dù gọi được hai
  aiWorlds1: { value: 2, min: 1, max: 12, step: 1 },          // Vừa: số tay bài tưởng tượng của đối thủ
  aiWorlds2: { value: 4, min: 1, max: 12, step: 1 },          // Khó
  aiWorlds3: { value: 8, min: 1, max: 16, step: 1 },          // Siêu Khó
  aiReplies1: { value: 1, min: 1, max: 4, step: 1 },          // Vừa: số cách đáp trả của đối thủ xét trong mỗi tay tưởng tượng
  aiReplies2: { value: 2, min: 1, max: 4, step: 1 },          // Khó
  aiReplies3: { value: 3, min: 1, max: 4, step: 1 },          // Siêu Khó
  aiShortlist: { value: 14, min: 4, max: 40, step: 1 },       // số nước đi được xét kỹ (sau vòng lọc nhanh)
  aiCaution: { value: 0.3, min: 0, max: 1, step: 0.05 },      // Siêu Khó: trọng số cho tình huống xấu nhất
  phantomHit: { value: 5, min: 0, max: 12, step: 1 },          // vòng lọc nhanh: đòn giả định của người chơi
  aiCycleValue: { value: 1.2, min: 0, max: 4, step: 0.1 },     // máy coi trọng việc thay bài trên tay bao nhiêu (điểm mỗi lá đánh ra)

  // ---- Online server wake-up (máy chủ miễn phí ngủ sau 15 phút vắng người) ----
  wakeExpectSecs: { value: 50, min: 10, max: 120, step: 5 },    // thời gian đánh thức thường gặp, để vẽ thanh tiến độ màn chờ
  wakeGiveUpSecs: { value: 100, min: 30, max: 300, step: 10 },  // gọi mãi chừng này giây không dậy thì báo lỗi
  wakeKeepMins: { value: 10, min: 0, max: 14, step: 1 },        // khi game đang mở, cứ chừng này phút gọi máy chủ một lần cho nó khỏi ngủ (0 = tắt)
  wakeTickSecs: { value: 30, min: 5, max: 120, step: 5 },       // cứ chừng này giây xem đã đến lúc gọi máy chủ lần nữa chưa (đọc lúc mở game)
  wakeReturnMins: { value: 5, min: 1, max: 14, step: 1 },       // quay lại tab sau chừng này phút trở lên thì gọi máy chủ ngay
  wakeKnockSecs: { value: 2.5, min: 1, max: 10, step: 0.5 },    // máy chủ chưa dậy: chờ chừng này giây rồi gọi lại
};
