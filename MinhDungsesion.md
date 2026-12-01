# MinhDungsesion — Nhật ký làm việc HANARE Solution 2

- **Ngày:** 01/12/2026
- **Nhánh:** `solution2-harness-bugfix` (**chưa commit, chưa push**)
- **Yêu cầu của bạn:** dựa trên `HANARE_SOLUTION2_CORE_REQUIREMENTS.md` để làm việc; chia 3 agent; làm xong thì đóng vai tester kiểm thử chi tiết, sửa hết lỗi; ghi lại toàn bộ vào file này.

---

## 1. Kết quả cuối

| Chỉ số | Lúc bắt đầu | Lúc kết thúc |
|---|---|---|
| Test Backend | 226 / 0 lỗi | **262** / 0 lỗi |
| Test Frontend | 176 / 0 lỗi | **250** / 0 lỗi |
| Lint + build FE | sạch | sạch |
| Harness nghiệm thu | 32/32 PASS | **39/39 PASS, ALL GREEN** (01/12/2026 13:51) |

**53 mục lỗi / thiếu sót đã sửa:** 1 Nghiêm trọng, 14 Cao, 18 Trung bình, 20 Thấp. Một vài mục trùng chủ đề giữa Backend và Frontend.

**Điều đáng chú ý nhất:** lúc bắt đầu, mọi test đều xanh và harness báo ALL GREEN, nhưng hệ thống vẫn có lỗi ghi điểm nhầm người, lộ ghi chú riêng và hỏng thao tác chính của Trưởng nhóm (TL). Test xanh khi đó chỉ chứng minh những gì test đã nghĩ tới.

Ba lỗi nặng nhất:
1. **AU-01:** khóa phương án điểm *sau* khi đăng yêu cầu thì người gốc nhận điểm, Helper được 0.
2. **AU-04:** ghi chú xử lý riêng của TL đọc được bởi mọi thành viên qua `GET /tasks/{id}`.
3. **UI-01:** bấm `Đưa lên Workspace` thì form không chọn sẵn task (lần đầu mở, khi dữ liệu chưa tải).

---

## 2. Trình tự công việc

1. **Khảo sát:** đọc tài liệu yêu cầu, `docs/SOLUTION2_CONFORMANCE.md`, `docs/BUG_REPORT.md`, harness. Repo đã có một bản triển khai Solution 2 từ commit `d519889`.
2. **Đo nền:** `npm ci`, chạy harness đầy đủ.
3. **Chia 3 agent chạy song song**, mỗi agent một phạm vi để không ghi đè nhau:

   | Agent | Phạm vi | Được sửa code |
   |---|---|---|
   | 1. Backend | Quy tắc nghiệp vụ §2–§8, quyền, riêng tư, đồng thời | Chỉ `BE/` |
   | 2. Frontend | Màn M1–M3, L1–L3, khớp dữ liệu với BE | Chỉ `FE/` |
   | 3. Kiểm toán độc lập | Chạy hệ thống thật trên bản sao sạch (cổng 28090), thử phá | Không, chỉ báo cáo |

4. **Ghép kết quả:** chuyển 5 yêu cầu của FE và 17 lỗi của kiểm toán cho agent Backend; sau đó gọi lại agent Frontend để nối 12 mục thay đổi hợp đồng. Agent Frontend bị ngắt một lần do giới hạn API (chưa sửa gì ở lượt đó) và được cho chạy tiếp.
5. **Tôi đóng vai tester, phần API:** chạy lại các script tái hiện của agent kiểm toán trên code đã sửa, rồi viết thêm kịch bản tấn công riêng vào các tính năng mới.
6. **Tôi đóng vai tester, phần giao diện:** bấm thật trên Chrome với 5 tài khoản demo, cả khổ điện thoại. Tìm thêm 9 lỗi (UI-01…UI-09), mỗi lỗi sửa theo kiểu test đỏ trước.
7. **Cập nhật tài liệu và harness**, chạy lại toàn bộ.

---

## 3. Lỗi đã sửa

Mức: **NT** Nghiêm trọng · **C** Cao · **TB** Trung bình · **T** Thấp.

### 3.1 Agent Kiểm toán tìm, Agent Backend sửa (AU-18 do tôi thêm)

Test: `BE/src/test/java/app/hanare/help/Solution2GapTest.java` (tên test bắt đầu bằng mã, ví dụ `au01_…`).

| Mã | Mức | § | Lỗi | Cách sửa |
|---|---|---|---|---|
| AU-01 | NT | §1, L3 | Khóa điểm sau khi đăng: điểm ghi cho người gốc, Helper 0 | Gắn quỹ cho yêu cầu đang mở; chuyển quyền nhận theo quỹ hiện tại của task |
| AU-02 | C | §6.3 | Khóa điểm sau bàn giao: quỹ tính vào giỏ của Helper | Quỹ thuộc người phụ trách gốc, quyền nhận thuộc Helper |
| AU-03 | C | L2-1 | Task đổi phạm vi/hạn sau khi có đề nghị vẫn chấp thuận được | Buộc xác nhận lại đề nghị |
| AU-04 | C | §6.11 | **Lộ** ghi chú của TL cho mọi thành viên | Không chép vào kế hoạch; che cả dữ liệu cũ khi đọc |
| AU-05 | C | §4, §8.1 | Gửi báo cáo hoặc qua giờ chốt thì mất nút `Cần giúp đỡ` và không đăng được | Đề nghị riêng dùng được cho mọi task chưa DONE; đăng Workspace không còn xét báo cáo |
| AU-06 | C | §6.8 | Helper im lặng: TL không có đường nào xử lý | TL được `Kết thúc bàn giao`, bắt buộc lý do |
| AU-07 | C | L3 | Hàng đợi duyệt thiếu nhãn làm thay, người gốc, điểm | Bổ sung field cho hàng đợi |
| AU-08 | TB | L2-6 | Hạn đã qua vẫn bàn giao, Helper bị tính trễ ngay | TL phải chốt hạn xử lý tiếp trước |
| AU-09 | TB | §3 | Người duyệt độc lập được mời duyệt rồi bị 403 | Thống nhất một người duyệt |
| AU-10 | TB | §8.14 | Lịch sử task không có bàn giao, ghi điểm | Ghi thêm sự kiện |
| AU-11 | TB | M1 | Yêu cầu hết hiệu lực vẫn nhận đề nghị | Chặn và nêu lý do |
| AU-12 | T | | Sau hoàn trả vẫn hiện Helper là người thực hiện | Chỉ vòng cũ mới đọc theo snapshot |
| AU-13 | T | | Sau chuyển kỳ vẫn hiện hạn cũ | Trả `currentDeadline`, giữ hạn đã đồng ý |
| AU-14 | T | | Số trang rất lớn gây lỗi 500 | Sửa tràn số |
| AU-15 | T | | Tiêu đề toàn ký tự vô hình; link nội bộ viết ngụy trang vẫn nhận | Siết kiểm tra |
| AU-16 | T | | Ký tự NUL trả 409 sai nghĩa | Trả 400 |
| AU-17 | T | | Thứ tự sai khi trùng thời điểm | Sắp xếp ổn định, dùng đồng hồ ứng dụng |
| AU-18 | TB | L2 | `Không chọn` chỉ ẩn trên máy, tải lại là hiện lại | Thêm `POST /support-offers/{id}/decline` |

### 3.2 Agent Backend tự tìm

| Mã | Mức | Lỗi |
|---|---|---|
| BE-01 | C | Hoàn trả task Helper đã báo cáo: kẹt `409` mãi (vi phạm khóa ngoại) |
| BE-02 | C | Hoàn trả sau giờ chốt khi job chưa chạy: snapshot kỳ cũ bị ghi sai người |
| BE-03 | TB | Helper nộp vào URL vòng cũ: bản nộp âm thầm vào vòng mới |
| BE-04 | T | Task đã nộp mất nhãn "chờ duyệt" trong nhóm quá hạn / cần hỗ trợ |
| BE-05 | TB | Người gốc không được thông báo bàn giao khi nhóm chưa có điểm |
| BE-06 | C | Yêu cầu đã có người biến mất khỏi Workspace → thêm `tab=ASSIGNED` |
| BE-07 | T | Người gốc không phân biệt task chuyển đi đã ghi điểm hay chưa |
| BE-08 | T | Đổi người duyệt khi yêu cầu đang mở làm lệch người duyệt |
| BE-09 | TB | Hoàn trả khi Helper còn đề xuất kế hoạch dở: người gốc không nộp được |

Agent Backend báo: chạy `Solution2GapTest` trên bản code cũ cho 31 failure + 4 error trên 36 test (1 test xanh sẵn là kiểm chống đua).

### 3.3 Agent Frontend

| Mã | Mức | Lỗi |
|---|---|---|
| FE-01 | C | Hàng đợi duyệt trên Dashboard không có nhãn `Nhận làm thay`, Helper, người gốc, điểm |
| FE-02 | C | Đề nghị đã rút / không chọn vẫn có nút `Chấp thuận` |
| FE-03 | C | `Đưa lên Workspace` mở form trống, không lấy dữ liệu task gốc |
| FE-04 | C | Chi tiết task không có lối tới đề nghị riêng |
| FE-05 | TB | Người gửi thấy "TL chưa phản hồi" dù TL đã đăng |
| FE-06 | TB | Hộp "Xem lại phạm vi" thiếu phạm vi, độ khó; không bỏ tick khi phạm vi đổi |
| FE-07 | TB | Lịch sử điểm không bao giờ có nút `Mở task` (test cũ dùng dữ liệu giả sai nên xanh) |
| FE-08 | TB | Bị chặn đăng/chấp thuận mà không có bước tiếp theo |
| FE-09 | TB | Task đang đăng không nói rõ người thực hiện chưa đổi |
| FE-10 | T | Nút ghi "Cần cập nhật", tài liệu yêu cầu `Cần bổ sung` |
| FE-11 | TB | Ghi cứng "Nhắc trước 7 giờ" thay vì tính theo dữ liệu |
| FE-12 | T | Duyệt xong Workspace còn trạng thái cũ |
| FE-13 | T | Thông báo sai khi yêu cầu bị đóng; gặp 409 không tải lại |
| FE-14 | T | Yêu cầu đã hoàn tất vẫn ghi "+điểm khi TL duyệt" |
| FE-15 | T | Checkpoint tuần không gắn nhãn task làm thay |
| FE-16 | TB | Task chọn sẵn không đăng được thì không giải thích; gửi nhầm mã đề nghị riêng |
| FE-17 | TB | Hộp đề nghị biến mất không báo gì khi yêu cầu vừa có người |

Vòng 2, Frontend nối: hạn xử lý tiếp, nút `Không chọn` thật, tab `Đã có người nhận`, `Kết thúc bàn giao`, lý do bị chặn, mã lỗi mới, hàng đợi duyệt, điểm đã ghi / chưa ghi, thông báo mới.

### 3.4 Tôi tìm được khi test giao diện

| Mã | Mức | Lỗi | Nguyên nhân & cách sửa | Test |
|---|---|---|---|---|
| UI-01 | C | `Đưa lên Workspace` mở form với ô Task trống khi dữ liệu chưa tải (luôn bị ở bản chạy demo; bản build bị khi người dùng chuyển ô sớm) | Hộp thoại focus ô `<select>` rỗng rồi focus rời đi, `register()` đọc ngược giá trị rỗng từ DOM. Đổi sang `useController` | `CreateHelpPreselect.test.tsx` |
| UI-02 | T | Bấm Đăng chỉ báo một lỗi, ô hạn mới trống không báo | Thêm rule ngay trên ô | `HandoffDeadline.test.tsx` |
| UI-03 | T | Điện thoại: nhãn trạng thái dài bị cắt "…" | Cho chip xuống dòng | grep trong harness (không đo được bố cục bằng jsdom) |
| UI-04 | TB | Mở popup là ô đầu đã báo lỗi đỏ | `useDialogBehavior` kéo focus ra ngoài khi hộp còn mở (chỉ ở bản chạy dev/demo, do `StrictMode`) | `Dialog.test.tsx` |
| UI-05 | T | Task đã chuyển đi ghi "Nguồn: Tự làm" | Ghi "Phần của bạn, đã chuyển đi" | `HistoryLink.test.tsx` |
| UI-06 | T | Bản đã được chấp nhận vẫn gắn "Bản TL sẽ xét" | Thêm điều kiện chưa có quyết định | `SubmissionsSection.test.tsx` |
| UI-07 | TB | Phần việc đã hoàn trả vẫn ghi "chờ nghiệm thu / khi TL duyệt" | Truyền trạng thái hoàn trả vào khối phạm vi | `Handoff.test.tsx` [T-04] |
| UI-08 | T | Phần việc đã hoàn trả vẫn ghi "đang chờ chốt vòng mới" | Ẩn khi đã hoàn trả | `Handoff.test.tsx` [T-04] |
| UI-09 | T | Ô chốt hạn vòng sau trong khung duyệt dùng control thô; thiếu ngày lại báo lỗi ở ô mô tả | Dùng `FormField`, lỗi đúng ô | `TaskDetail.test.tsx` |

Test tự động cũ không bắt được UI-01 và UI-04 vì chạy không có `StrictMode` và focus trong jsdom khác trình duyệt thật.

---

## 4. Tôi đã test gì

### 4.1 Qua API trên hệ thống thật

- Chạy lại script tái hiện của AU-01…AU-16 trên code đã sửa: tất cả đã hết. AU-17 chỉ dựa vào test tự động.
- Tấn công tính năng mới: quyền của `decline` và `Kết thúc bàn giao`, đua `decline` với `accept` (chỉ một lệnh thắng), 5 lệnh hoàn trả song song (chỉ sinh một yêu cầu kế nhiệm), giá trị hạn mới sai.
- Chuỗi A → B (trả lại) → C rồi mới khóa điểm: chỉ C được ghi điểm, A không bị trừ điểm đã xác nhận.
- TL bỏ không duyệt 2 kỳ: giữ `SUBMITTED`, không tự ghi điểm. 8 lệnh duyệt song song: đúng một khoản điểm.
- Dò rò rỉ: gắn chuỗi đánh dấu vào nội dung riêng, đọc các endpoint GET của nhóm (khoảng 120–170 URL) bằng người ngoài cuộc: không thấy, không có lỗi 500.

### 4.2 Trên giao diện (Chrome)

Đã bấm: đăng nhập nhiều vai; Dashboard và bảng task theo Member (thứ tự, đỏ/vàng pastel, một dòng); đăng task quá hạn kèm hạn mới; đề nghị; `Không chọn`; `Chấp thuận` (bấm đúp); My Tasks của Helper; nộp kết quả (link sai, bấm đúp); điểm của Helper trước và sau nghiệm thu; điểm của người gốc sau bàn giao (sau nghiệm thu kiểm qua API và test); thông báo dẫn đúng task; `Cần giúp đỡ` (2 task); TL xử lý riêng; đăng từ đề nghị riêng; Helper báo không thể hoàn thành; TL `Tiếp tục`; TL `Kết thúc bàn giao`; `Chấp nhận`; `Cần sửa` kèm hạn vòng sau; tab `Đã có người nhận`; khổ 390px và 320px (Workspace, chi tiết, checkpoint, bảng Member).

Tài liệu đối chiếu cũ ghi Dashboard TL **chưa từng được kiểm bằng mắt**. Lần này đã kiểm.

### 4.3 Đối chiếu checklist §8 của tài liệu yêu cầu

Cả 15 dòng nghiệm thu đều đã được kiểm bằng test tự động, và phần lớn thêm bằng API hoặc giao diện. Riêng dòng "mất liên lạc" chỉ kiểm được vế *không tự ép ai nhận*; quy tắc chuyển điểm khi người gốc không xác nhận đang chờ Product Owner.

---

## 5. Thay đổi hành vi — **bạn nên đọc và xác nhận**

Đây là các quyết định tôi hoặc agent đã tự đưa ra. Mỗi mục đều đảo lại được.

1. **Thêm endpoint `Không chọn`.** Hợp đồng API cũ ghi chủ ý "không có API".
2. **TL tự `Kết thúc bàn giao` được khi Helper không phản hồi** (bắt buộc lý do). Spec v1.2 ghi "TL **cùng các bên** xác nhận hoàn trả".
3. **Yêu cầu của task đã quá hạn không nhận đề nghị** cho tới khi TL đặt hạn xử lý tiếp. Server vẫn cho đăng không kèm hạn (yêu cầu ở trạng thái tạm ngưng); giao diện bắt nhập.
4. **`Cần giúp đỡ` và `Đưa lên Workspace` không còn bị khóa** sau khi gửi báo cáo hoặc qua giờ chốt. Quy tắc này nằm trong API_CONTRACT §4.7 cũ. `Chấp thuận` vẫn bị khóa nếu người gốc đã gửi báo cáo của kỳ đang mở.
5. **Đổi phạm vi, hạn hoặc tên yêu cầu thì mọi đề nghị phải xác nhận lại.**
6. **Task của TL đã bàn giao** do người duyệt độc lập đã công bố lúc đăng duyệt.
7. **Chip trạng thái toàn app được xuống dòng** thay vì cắt chữ.
8. **Test cũ đã sửa** vì chúng mã hóa hành vi cũ: 2 assertion trong `CheckpointWorkflowTest`; nhãn `Cần bổ sung` trong `Handoff.test.tsx`; `[S2-C6]` viết lại theo API mới; bỏ test ẩn/hiện đề nghị của vòng 1.
9. **Nới thời gian chờ của test FE** (`findBy` 4 giây, mỗi test 15 giây) vì chạy song song bị đỏ ngẫu nhiên.

---

## 6. Cần bạn hoặc Product Owner chốt (tôi **không** tự quyết)

1. **Nhắc checkpoint 6 giờ hay 7 giờ?** Tài liệu Solution 2 §7 ghi 6 giờ; spec v1.2 (C06, "yêu cầu trực tiếp của chủ sản phẩm") và code là **7 giờ**. Chưa đổi.
2. Năm điểm ở §9 của tài liệu yêu cầu (công thức `P_t`, mất liên lạc, sát deadline dự án, hỗ trợ một phần, thông báo ngoài app).
3. Người gốc đọc được lý do "không thể hoàn thành" của Helper và ghi chú xử lý của TL (hợp đồng hiện coi họ là một bên). Có nên ẩn theo §6.11?
4. Mọi Member xem được `review-preview` chứa điểm đã xác nhận của người khác.
5. TL đảo khoản điểm rồi cấp lại cho người gốc mà không cần ai xác nhận.
6. Khung duyệt **chọn sẵn `Chấp nhận`** và không hỏi xác nhận, trong khi điểm đã ghi khó đảo.
7. Biểu ngữ phía Helper ghi "Cần bổ sung kết quả" cho cả `Cần sửa` lẫn `Cần bổ sung` (đúng theo tên trạng thái của spec nhưng dễ nhầm).
8. Mô phỏng điểm vẫn liệt kê task đang chờ duyệt vào "có thể chuyển đi" (đúng hợp đồng, nhưng trái cảm giác với §6.7).
9. Sau khi TL đăng yêu cầu từ đề nghị riêng, task rời nhóm ưu tiên "Cần hỗ trợ" dù chưa có người nhận.

---

## 7. Hạn chế còn lại và phần chưa làm

- Chưa test trên điện thoại thật (mô phỏng bằng khung 390px/320px), chưa test trình duyệt khác ngoài Chrome.
- Chưa test lịch chạy theo thời gian thực (chỉ dùng đồng hồ demo), profile production, đăng nhập Google, tải lớn.
- Đồng hồ demo đứng yên nên các thông báo trùng giờ hiển thị thứ tự ngẫu nhiên.
- Sửa yêu cầu không xóa trắng được "Đầu ra" và "Công sức dự kiến".
- Sau bàn giao, thẻ task của Helper vẫn mang số lần lỡ checkpoint của người gốc.
- Task chưa duyệt kế hoạch không có `Cần giúp đỡ`.
- Người duyệt độc lập không phải TL không thấy hàng đợi duyệt trên Dashboard.
- Task được duyệt DONE trước khi khóa điểm thì không bao giờ được ghi điểm (agent suy từ đọc code, **chưa viết test**; hành vi có sẵn).

---

## 8. Thay đổi hợp đồng API

Chi tiết ở `docs/API_CONTRACT.md` §J.1.

- Mới: `POST /support-offers/{offerId}/decline`; `tab=ASSIGNED`; `deadline?` khi đăng/sửa yêu cầu; `resolve-discussion` dùng được khi đang thực hiện.
- Field mới: `offerBlockedReason`, `acceptBlockedReason`, `helperSupportRequestId`, `currentDeadline`, `originalAssignee/currentExecutor/points/takeover/takeoverLabel/supportWorkId` (hàng đợi duyệt), `recorded`.
- Mã lỗi mới: `HANDOFF_DEADLINE_REQUIRED`, `HANDOFF_DEADLINE_INVALID`, `DEADLINE_CHANGE_NOT_ALLOWED`, `CHECKPOINT_ALREADY_REPORTED`, `TASK_CHANGED_SINCE_PUBLISH`.
- Không thêm migration cơ sở dữ liệu.

Tài liệu khác đã cập nhật: `docs/SPEC_ISSUES.md`, `docs/SOLUTION2_CONFORMANCE.md`, `docs/BUG_REPORT.md` (Đợt 3), `docs/api-types.ts`, `harness/requirements.json` (thêm S2-G1…G7).

---

## 9. Cách tự kiểm lại

```
harness\harness.cmd          # BE + FE + đối chiếu yêu cầu (≈ 5 phút); báo cáo ở harness\reports\latest.md
run-demo.cmd                 # chạy demo, mở http://localhost:5173
```

Tài khoản demo hiện ngay ở màn đăng nhập. Gợi ý đi thử:
1. TL → Dashboard → bấm Trần Thị Cúc → `Đưa lên Workspace` ở task quá hạn.
2. Phạm Quốc Bảo → Hỗ trợ → `Mình có thể hỗ trợ`.
3. TL → `Chấp thuận`.
4. Bảo → Công việc → `Gửi kết quả`.
5. Tua đồng hồ qua giờ chốt (`POST /api/v1/demo/clock`), TL duyệt, xem màn Điểm của Bảo và Cúc.

---

## 10. Ghi chú vận hành

- Không commit, không push, không tạo nhánh.
- Từ giai đoạn cuối, theo yêu cầu của bạn, áp dụng skill `ponytail`: sửa nhỏ nhất đủ đúng, không chép lại tài liệu. Code viết trước đó (gồm của 3 agent) **chưa** được rà lại theo tiêu chí này.
- Sau khi dừng server còn sót 2 tiến trình Vite và 3 PostgreSQL nhúng do tôi bật; đã tắt đúng các tiến trình đó. Cổng 8080 và 5173 đã trống. Một PostgreSQL nhúng khác (PID 5992, chạy từ 08:10, trước lần chạy đầu của tôi) tôi **để nguyên** — nếu bạn không dùng thì tắt tay.
- `harness/reports/history.log` có dòng `RED` lúc 13:54: đó là lần chạy riêng tầng `static` (theo thiết kế không bao giờ báo ALL GREEN), yêu cầu vẫn 39/39. Lần chạy đầy đủ cuối là 13:51, ALL GREEN.
- Lỗi đỏ trong console trong lúc test (`useController is not defined`, sai thứ tự hook) là do Vite nạp code đang sửa dở; tải lại trang thì sạch.
- Script kiểm thử API tạm thời nằm trong thư mục scratchpad của phiên làm việc, không đưa vào repo.
