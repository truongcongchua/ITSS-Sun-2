# HANARE — Solution 2: Hỗ trợ tự nguyện và ghi nhận đóng góp

> **Loại tài liệu:** Bản dự thảo yêu cầu chức năng và luồng nghiệp vụ cho Developer (MVP) — **chờ Product Owner review**.  
> **Mục tiêu:** Khi một thành viên không thể hoàn thành task, nhóm có thể hỗ trợ **trên tinh thần tự nguyện**, minh bạch phần việc và ghi nhận công bằng đóng góp thực tế.  
> **Phạm vi:** Solution 2; liên kết với kế hoạch, deadline, checkpoint và nghiệm thu của Solution 1\. Không quy định chi tiết layout FE ngoài các thông tin/hành động nghiệp vụ bắt buộc.

## 1\. Overview

Trong quá trình làm project, Member có thể gặp khó khăn hoặc bỏ lỡ checkpoint. **TL xác minh tình hình**; nếu cần người làm thay, TL đăng **một task chưa được nghiệm thu** lên bảng hỗ trợ chung. Thành viên khác **tự lựa chọn** có đề nghị nhận hay không; TL xem và chọn người phù hợp. Người nhận hỗ trợ (Helper) thực hiện, nộp minh chứng và chờ TL nghiệm thu theo checkpoint chung.

Hệ thống ghi nhận đóng góp theo **quỹ điểm 100% cho toàn dự án**. Mỗi người có phần phân công ban đầu `100 / N` (N là số thành viên trong phương án phân công gốc). Nếu Helper nhận **làm thay toàn bộ task**, hệ thống ghi nhận người thực hiện mới nhưng **chưa cộng/trừ điểm hiển thị của A/B ngay khi bàn giao**. Chỉ khi Helper hoàn thành và TL nghiệm thu `DONE`, hệ thống mới cập nhật điểm: Helper nhận trọn `P_t`, người gốc không được nhận `P_t` của task đó. Không trừ lại một khoản điểm đã kiếm trước đó; task chưa nghiệm thu vốn chưa được cộng vào điểm đã xác nhận của người gốc.

Không tự động ép thành viên nhận việc, không tạo nợ công, không công khai lý do cá nhân trong báo cáo khó khăn và không làm tăng tổng quỹ điểm của dự án.

## 2\. Luồng chung

1. **Phát hiện cần hỗ trợ:** Member có thể báo khó khăn riêng cho TL; hoặc TL phát hiện task quá hạn/nguy cơ từ Dashboard Solution 1 rồi liên hệ xác minh.  
2. **TL quyết định:** Nếu chỉ cần hướng dẫn thì TL xử lý riêng. Nếu task cần **người làm thay**, TL đăng yêu cầu công khai kèm nội dung, đầu ra, deadline, mức khó và điểm `P_t` cố định.  
3. **Member tự nguyện đề nghị:** Các thành viên xem bảng hỗ trợ, đọc kỹ phạm vi, chọn `Mình có thể hỗ trợ` và gửi đề nghị. Chưa được chọn thì chưa có trách nhiệm thực hiện.  
4. **TL lựa chọn Helper ngay trong Workspace:** TL mở task đã đăng, xem các Member tự nguyện đề nghị và chấp thuận **một** người. Hệ thống chuyển người thực hiện hiện tại của **task gốc** sang Helper, đưa task vào **My Tasks / checkpoint** của Helper; không nhân bản task, không cộng/trừ điểm lúc này.  
5. **Helper thực hiện và nộp kết quả trên Solution 1:** Sau bàn giao, task được đưa vào **My Tasks / Checkpoint tuần** của Helper. Helper làm task, cung cấp mô tả, link/minh chứng qua popup báo cáo task hiện có; kết quả ở trạng thái `SUBMITTED`, chờ nghiệm thu.  
6. **TL nghiệm thu sau checkpoint tại màn review Solution 1:** Đạt → task `DONE`, đóng yêu cầu hỗ trợ và **lúc này mới tự động cập nhật điểm**: Helper được cộng trọn `P_t`, người gốc không được cộng phần task đã chuyển. Không đạt → TL ghi lỗi, yêu cầu sửa và chốt deadline xử lý tiếp theo cơ chế Solution 1; chưa thay đổi điểm đã xác nhận.  
7. **Minh bạch kết quả:** Member xem **điểm đã xác nhận** và lịch sử task chuyển/nhận. Trước nghiệm thu, task nhận giúp mang nhãn `Chờ nghiệm thu — chưa tính điểm`, không hiển thị như một giao dịch cộng/trừ đã xảy ra.

> **Ranh giới với Solution 1:** Solution 1 phụ trách **My Tasks, checkpoint, nộp minh chứng, yêu cầu giúp đỡ và duyệt task**; Solution 2 phụ trách **workspace hỗ trợ công khai, đề nghị tự nguyện, chọn Helper, bàn giao và ghi nhận điểm**. Hai Solution phải dùng **cùng task, cùng lịch sử và cùng kết quả duyệt**, không nghiệm thu hai lần cho một đầu ra.

## 3\. Vai trò và chức năng tổng quát

| Vai trò | Chức năng chính |
| :---- | :---- |
| **Member cần hỗ trợ (người phụ trách gốc)** | Nhấn **`Cần giúp đỡ`** tại My Tasks hoặc task trong checkpoint tuần của Solution 1 để báo riêng cho TL; xem phương án TL xử lý; theo dõi task được đăng hỗ trợ, bàn giao và kết quả; xem biến động quyền nhận điểm của bản thân. |
| **Member khác / Helper** | Xem workspace hỗ trợ; tự nguyện đề nghị nhận task hoặc rút đề nghị trước khi được chọn; sau khi TL chọn, task xuất hiện trong **My Tasks / checkpoint** của mình như task thông thường; nộp kết quả ở Solution 1 và xem điểm đã ghi nhận. |
| **TL** | Quản lý từng Member ngay trong Dashboard; xem mọi task, ưu tiên task quá hạn/cần hỗ trợ; đẩy task đủ điều kiện lên Workspace; xem người tự nguyện đề nghị và chấp thuận Helper; nghiệm thu sau checkpoint và cập nhật điểm một lần. |

> TL cũng có thể là Member trong nhóm, nhưng **không tự nhận hỗ trợ do mình đăng hoặc tự duyệt điểm mình nhận**. Quy tắc người duyệt độc lập đối với task thường của TL tham chiếu Solution 1/đặc tả gốc.

## 4\. Màn hình và nghiệp vụ của Member / Helper

**Điểm vào từ Solution 1 (không tạo màn mới):** Tại **My Tasks** hoặc danh sách task có deadline trong checkpoint tuần, mỗi task Member đang phụ trách có nút **`Cần giúp đỡ`**. Member bấm nút, chọn/nhập task và mô tả khó khăn → gửi **thông báo riêng cho TL**. TL liên hệ, trao đổi riêng với Member; nếu cần người làm thay, TL mới đưa task lên **workspace hỗ trợ công khai**. Việc bấm `Cần giúp đỡ` không tự chuyển task, đổi deadline hay làm mất điểm.

### M1. Support Workspace — Không gian công việc cần hỗ trợ

**Mục đích:** Giúp các thành viên biết nhóm đang cần người thực hiện task nào và cân nhắc khả năng hỗ trợ.

**FE bắt buộc:** Danh sách các yêu cầu do TL đăng; mỗi mục cho biết **tên task, mô tả/phạm vi, đầu ra cần bàn giao, deadline, độ khó, điểm `P_t` có thể nhận** và trạng thái đang tìm người/đã có người. Có thao tác mở chi tiết. Developer tự thiết kế card, bộ lọc, thứ tự ưu tiên và bố cục.

**Nghiệp vụ:** Member có thể xem yêu cầu trong nhóm nhưng không tự đăng yêu cầu làm thay công khai. Không hiển thị nội dung trao đổi khó khăn riêng giữa người gốc và TL. Task đã có Helper hoặc không còn hợp lệ không được tiếp tục nhận đề nghị mới.

### M2. Help Request Detail — Chi tiết và đề nghị nhận việc

**Mục đích:** Để người muốn giúp hiểu rõ mình sẽ phải làm **toàn bộ task** trước khi tự nguyện đề nghị.

**FE bắt buộc:** Hiển thị đầy đủ phạm vi, tiêu chí nghiệm thu, deadline, độ khó, điểm `P_t`, người cần hỗ trợ và điều kiện **“Chỉ nhận điểm sau khi TL nghiệm thu”**; có nút `Mình có thể hỗ trợ` / `Gửi đề nghị`.

**Luồng nghiệp vụ:**

1. Member đọc và xác nhận phạm vi → gửi đề nghị → `PENDING`.  
2. Trước khi TL chọn, Member có thể rút đề nghị → `WITHDRAWN`.  
3. TL chưa chấp thuận thì không được tự coi task là đã chuyển giao.  
4. Nếu được chọn và TL hoàn tất bàn giao, Member nhận thông báo; task hiển thị ở **My Tasks** của mình và ở checkpoint tương ứng bên Solution 1\. Không mở màn hình thực hiện hỗ trợ riêng.  
5. Nếu không được chọn hoặc bỏ qua yêu cầu, **không bị trừ điểm hay ghi nhận tiêu cực**.

**FE còn lại:** Dev tự thiết kế preview, hộp xác nhận và cách phản hồi trạng thái; không dùng nút gây hiểu lầm là “Nhận việc ngay” khi vẫn cần TL chấp thuận.

### M3. My Contributions — Điểm của tôi và lịch sử đóng góp

**Mục đích:** Cho Member hiểu rõ đóng góp đã được xác nhận và quyền nhận điểm thay đổi ra sao khi làm thay hoặc được người khác làm thay.

**FE bắt buộc:** Hiển thị **điểm đã được TL xác nhận**, phần phân công ban đầu và lịch sử task **đã chuyển đi / nhận thêm**. Task Helper đang làm chỉ hiển thị `Chưa tính điểm — chờ nghiệm thu`, **không thực hiện cộng/trừ điểm trên giao diện lúc TL vừa chọn Helper**. Dev tự chọn cách trình bày phù hợp, không yêu cầu bảng xếp hạng.

**Ví dụ minh họa:** Nhóm 5 người, phần ban đầu 20 điểm %/người; A có task trị giá 10 điểm %. Khi TL chọn B làm thay, task chuyển sang B nhưng **điểm đã xác nhận của A và B chưa thay đổi**. Khi B nộp và TL duyệt đạt, B được ghi `+10 điểm %`; A **không được ghi 10 điểm % của task đó**. Nếu màn hình có hiển thị phần điểm dự kiến, phải điều chỉnh dự kiến khi bàn giao nhưng không biến nó thành điểm đã cộng hoặc đã trừ.

## 5\. Màn hình và nghiệp vụ của TL

### L1. Dashboard quản lý Member và Task — Phát hiện và đưa việc lên Workspace

**Mục đích:** TL nhìn nhanh tình hình từng thành viên, xử lý các task chậm hoặc cần hỗ trợ mà không phải mở thêm màn quản lý riêng.

**FE bắt buộc:**

- Dashboard có **khung/danh sách các Member**. Click một Member để xem **toàn bộ task** đang phụ trách, bao gồm task trong tuần, tồn đọng và task đã hoàn thành.  
- **Task quá deadline mà chưa có kết quả hợp lệ:** đưa **lên đầu**, nhấn **tên task bằng đỏ pastel**, kèm nhãn `Quá hạn` và deadline; không tô đỏ task đã nộp đúng hạn chỉ vì đang chờ TL duyệt.  
- **Task Member đã bấm `Cần giúp đỡ`:** đưa **lên nhóm ưu tiên**, dùng **vàng pastel** và nhãn `Cần hỗ trợ`. Nếu đồng thời quá hạn, **ưu tiên tín hiệu quá hạn đỏ** và hiển thị thêm nhãn cần hỗ trợ, tránh một task xuất hiện hai lần.  
- **Task `DONE`:** đẩy **xuống cuối** danh sách; các task `SUBMITTED` đang chờ duyệt phải có nhãn riêng.  
- Tại task hợp lệ, TL có hành động **`Đưa lên Workspace`**; có thể mở chi tiết để đọc mô tả, đầu ra, lần nộp và khó khăn được Member báo riêng.

**Nghiệp vụ:**

1. Với task cần giúp, TL nhận thông báo riêng, liên hệ Member để tìm hiểu. Nếu hỗ trợ bằng hướng dẫn là đủ, TL xử lý riêng và ghi nhận tình trạng; **không bắt buộc đăng lên Workspace**.  
2. Với task quá hạn hoặc có nguy cơ, TL có thể chủ động chọn `Đưa lên Workspace`, kể cả khi Member chưa bấm cần giúp, sau khi xác minh tình trạng phù hợp.  
3. Trước khi đăng, form/preview lấy từ **task gốc**: tên, mô tả, đầu ra/tiêu chí nghiệm thu, deadline, độ khó, **toàn bộ `P_t` cố định** và nội dung công khai. TL xác nhận rồi yêu cầu chuyển thành `OPEN`.  
4. Chỉ đăng task **chưa `DONE`**. Nếu `SUBMITTED` đang chờ TL duyệt, **phải nghiệm thu bản đã nộp trước**, không bỏ qua để bàn giao cho người khác.  
5. `OPEN` chỉ có nghĩa là **đang tìm người hỗ trợ**; người thực hiện vẫn là Member gốc, chưa chuyển điểm. Không công khai ghi chú khó khăn riêng.

**FE còn lại:** Dev tự chọn dạng dashboard, filter, popup, vị trí nút và cách hiển thị nhãn; các yêu cầu màu/ưu tiên trên là bắt buộc.

### L2. Workspace — Xem người đề nghị và chấp thuận bàn giao task

**Mục đích:** TL quản lý task đã công khai, xem ai tự nguyện nhận và chuyển trách nhiệm thực hiện một cách rõ ràng.

**FE bắt buộc:** Trong Workspace, TL mở từng task để thấy **danh sách các Member đã gửi đề nghị**; có nút `Chấp thuận` hoặc `Không chọn`, kèm thông tin task/đầu ra/deadline/độ khó/`P_t`.

**Luồng nghiệp vụ sau khi TL chấp thuận:**

1. TL chọn **một Helper** trong các đề nghị hợp lệ; hệ thống kiểm tra task chưa `DONE`, chưa có Helper khác và nội dung/deadline không bị đổi so với lúc Helper đồng ý.  
2. TL xác nhận bàn giao. Hệ thống cập nhật **người thực hiện hiện tại của cùng task gốc** thành Helper; giữ `task_id`, người gốc, các deadline/lần nộp/checkpoint cũ và lịch sử bàn giao.  
3. Task **xuất hiện trong My Tasks** của Helper và thuộc checkpoint theo deadline/vòng xử lý mới có hiệu lực. Task **không còn là việc Member gốc phải báo cáo ở các kỳ tương lai**, nhưng lịch sử checkpoint trước khi bàn giao vẫn giữ.  
4. Workspace chuyển task sang `Đã có người nhận`/`Đang thực hiện`, không nhận thêm đề nghị; thông báo cho Helper và Member gốc. Người không được chọn không bị đánh giá tiêu cực.  
5. **Chưa cộng hoặc trừ điểm khi bàn giao.** Hệ thống chỉ lưu task này dự kiến ghi toàn bộ `P_t` cho Helper **sau khi được TL nghiệm thu**.  
6. Nếu deadline cũ đã qua, TL phải chốt **deadline xử lý tiếp** trong checkpoint phù hợp theo Solution 1; không sửa ngược lịch sử kỳ cũ.

**Lưu ý:** Không tạo một task mới để Helper nhận; không tạo màn `My Support Work`. Helper sử dụng My Tasks, popup nộp kết quả và checkpoint hiện có của Solution 1\.

### L3. Nghiệm thu và cập nhật điểm — Tái sử dụng Solution 1

**Mục đích:** TL nghiệm thu đầu ra thực tế và chỉ khi đạt mới ghi nhận toàn bộ điểm task cho người làm thay.

**FE bắt buộc:** Không có màn nghiệm thu riêng cho Solution 2\. Trong hàng đợi review của Solution 1, task được gắn nhãn `Nhận làm thay`, hiển thị Helper hiện tại, Member gốc, minh chứng và `P_t`. TL dùng `Chấp nhận` / `Cần sửa` / `Cần bổ sung` như task thường.

**Nghiệp vụ:**

1. Helper thực hiện, nộp kết quả trong My Tasks/checkpoint Solution 1 → `SUBMITTED`, **chưa tính điểm**.  
2. Sau checkpoint, TL kiểm tra đúng minh chứng và đầu ra của task.  
3. Nếu đạt → task `DONE`, yêu cầu hỗ trợ `COMPLETED`; **cập nhật điểm ngay khi duyệt thành công**: Helper nhận đúng **`+P_t`**, Member gốc **không được tính phần `P_t` của task đã giao**. Chỉ có một khoản điểm chính thức cho task; không cộng đôi cả điểm task và điểm hỗ trợ.  
4. Nếu chưa đạt → nhập lỗi/yêu cầu sửa, chuyển `FIX_REQUIRED`/`UPDATE_REQUIRED`, chốt hạn vòng sau; **không cộng/trừ điểm đã xác nhận**.  
5. Nếu TL chưa duyệt → giữ `SUBMITTED`, không tự ghi điểm hoặc tự đẩy sang kỳ mới.

**Quy ước điểm để dev không hiểu sai chữ “cộng/trừ”:** Điểm của Member gốc chỉ bị giảm ở **phần phân công/dự kiến có thể kiếm**, vì task đã chuyển cho Helper. Nếu A chưa từng được cộng điểm task này, **không trừ trực tiếp `P_t` khỏi số điểm đã xác nhận của A**. Khi Helper được nghiệm thu, sổ điểm xác nhận chỉ cộng đúng `P_t` cho Helper; tổng điểm dự án không thay đổi và không vượt 100%.

**FE còn lại:** Dev tự thiết kế nhãn, thông báo và chi tiết lịch sử trong màn hiện có; không mở thêm màn nghiệp vụ trùng lặp.

## 6\. Quy tắc nghiệp vụ và trường hợp biên

1. **Báo cần giúp từ Solution 1:** Nút `Cần giúp đỡ` nằm trong task cá nhân và task checkpoint; tạo yêu cầu **riêng cho TL**, không trực tiếp đưa lên workspace chung. TL xác minh rồi mới công khai khi cần.  
2. **Tự nguyện:** Không tự giao việc, không đánh giá tiêu cực người bỏ qua/rút đề nghị đúng hạn.  
3. **Không nhân đôi task và điểm:** Một yêu cầu làm thay có điểm \= toàn bộ task; **một task gốc, một quỹ `P_t`, một người có quyền nhận điểm hiện tại**.  
4. **Tổng quỹ 100% cho cả dự án:** Không cấp lại 100% mỗi checkpoint; nhận task, chuyển task hay sửa task không tự phát sinh thêm điểm.  
5. **Phân biệt các mốc:** `Đề nghị` ≠ `Được chọn` ≠ `Đã nộp` ≠ `Được nghiệm thu` ≠ `Đã ghi điểm`.  
6. **Kiểm chứng:** Chỉ TL/người duyệt độc lập đúng quyền mới được chấp nhận kết quả; việc duyệt và ghi điểm phải nguyên tử, chống double-click/gửi trùng. Điểm đã xác nhận của A/B không đổi tại thời điểm bàn giao.  
7. **Task đang chờ nghiệm thu:** Không được chuyển làm thay để né việc TL phải duyệt bản đã nộp.  
8. **Helper không thể tiếp tục:** Phải có quyết định xử lý/bàn giao lại có lịch sử; không tự chuyển sang người khác hoặc tự thu hồi điểm đã xác nhận.  
9. **Người gốc quay lại:** Không tự giành lại task đã bàn giao hợp lệ; điều chỉnh có xác nhận và audit.  
10. **Trường hợp mất liên lạc:** TL có thể **đăng tìm người hỗ trợ** theo Solution 1\. Quy tắc cho phép **chuyển trách nhiệm/điểm khi người gốc không thể xác nhận** vẫn cần Product Owner chốt riêng.  
11. **Giữ riêng tư:** Không lộ nội dung báo khó khăn riêng qua bảng hỗ trợ, Dashboard công khai, notification hoặc API.  
12. **Bảo toàn lịch sử checkpoint:** Bàn giao sau checkpoint không sửa ngược kết quả/snapshot của kỳ trước.

## 7\. Yêu cầu phi chức năng tối thiểu

- **Dễ hiểu:** Member biết rõ mình đang *đề nghị* hay *đã được chọn*; task nhận giúp chưa tính điểm cho đến TL duyệt; responsive trên máy tính/điện thoại.  
- **An toàn:** Backend kiểm tra vai trò TL/Member, quyền truy cập nhóm và nội dung riêng tư; không tin điểm hay người duyệt truyền từ FE.  
- **Nhất quán:** Bàn giao, duyệt và ghi điểm không tạo trạng thái hoặc ledger trùng; lỗi giữa giao dịch phải rollback.  
- **Minh bạch:** Giữ lịch sử người phụ trách gốc, Helper, phạm vi đã đồng ý, nộp minh chứng, TL duyệt và thay đổi quỹ điểm.  
- **Liên kết:** Thông báo dẫn về đúng task/yêu cầu/hàng đợi tương ứng; checkpoint sử dụng **lịch chung và nhắc trước 6 giờ** đã chốt ở Solution 1, không tạo lịch báo cáo phụ.

## 8\. Yêu cầu nghiệm thu tối thiểu

- [ ] **My Tasks** và danh sách task trong checkpoint tuần của Solution 1 có nút `Cần giúp đỡ`; gửi yêu cầu riêng tới TL, người khác không xem được lý do riêng.  
- [ ] TL liên hệ, xử lý riêng trước; **chỉ TL** mới được đưa task lên workspace công khai nếu thật sự cần người khác làm thay.  
- [ ] Trong Dashboard TL, click Member xem toàn bộ task; task quá hạn lên đầu và tên đỏ pastel, task có yêu cầu giúp lên nhóm ưu tiên và vàng pastel, task DONE ở cuối; task đồng thời quá hạn và cần giúp không hiển thị trùng.  
- [ ] TL có nút `Đưa lên Workspace` tại task hợp lệ; có thể đăng từ task quá hạn hoặc task Member báo cần giúp sau xác minh.  
- [ ] TL có thể đăng yêu cầu cho task chưa được nghiệm thu với nội dung, đầu ra, deadline, độ khó và `P_t` cố định.  
- [ ] Member không tự đăng yêu cầu hỗ trợ công khai hoặc tự tạo điểm thưởng.  
- [ ] Các thành viên xem bảng hỗ trợ và tự nguyện gửi/rút đề nghị; chưa được chọn thì chưa bàn giao task.  
- [ ] Trong Workspace TL mở task xem người gửi đề nghị và chấp thuận một Helper. Bàn giao đổi người thực hiện của **cùng task**, giữ lịch sử; task hiển thị trong My Tasks/checkpoint của Helper, không có My Support Work. **Điểm đã xác nhận của cả hai không đổi khi mới bàn giao**.  
- [ ] Helper nộp minh chứng bằng **popup báo cáo task của Solution 1**, trạng thái chờ nghiệm thu; TL dùng cùng hàng đợi review để chấp nhận hoặc trả lại có lý do sau checkpoint.  
- [ ] Khi duyệt đạt, Helper nhận đúng một khoản `+P_t`; phần điểm task chuyển khỏi khả năng nhận của người gốc, **không tạo khoản trừ giả vào điểm đã xác nhận vốn chưa có**; người gốc không đồng thời nhận điểm cùng task.  
- [ ] Kết quả chưa đạt/chưa duyệt không làm tăng điểm đã xác nhận; task sửa giữ ID/quỹ/lịch sử cũ.  
- [ ] Tổng quỹ dự án không vượt 100%; điểm đã nhận, chưa nhận và khả năng nhận được hiển thị khác nhau.  
- [ ] Không cộng trùng khi TL nhấp duyệt hai lần, hai đường API cùng duyệt hoặc mạng gửi retry.  
- [ ] Người gốc/Helper đều có thể kiểm tra lịch sử bàn giao và ghi nhận theo quyền.  
- [ ] Không rò thông tin hỗ trợ riêng và không tự động ép người khác nhận task khi Member mất liên lạc.

## 9\. Điểm cần Product Owner review trước khi chốt

1. **Công thức `P_t`:** Đặc tả v1.2 xác nhận quỹ dự án 100%, `100/N` ban đầu và chuyển toàn bộ điểm task; **trọng số EASY/MEDIUM/HARD \= 1/2/3** và phân bổ theo tổng trọng số task ban đầu là **đề xuất thiết kế**, cần chốt trước khi dev lập quỹ điểm thật.  
2. **Trường hợp mất liên lạc:** Có cho TL chuyển trách nhiệm và toàn bộ `P_t` nếu người gốc không phản hồi, sau một quy trình xác minh/thông báo hay không? Không tự suy ra đồng thuận.  
3. **Thời điểm bàn giao và deadline:** Nếu Helper được chọn khi checkpoint của task đã qua, TL phải chốt vòng/deadline hợp lệ trong kỳ sau **trước khi hiển thị task trong checkpoint mới của Helper**; cần thống nhất cách xử lý trường hợp sát deadline dự án.  
4. **Xử lý hỗ trợ một phần:** MVP hiện chọn **chuyển toàn bộ task**. Việc tách task/quỹ để giao một phần chỉ thực hiện nếu có quy trình duyệt bổ sung; chưa cần xây tính năng chia điểm linh hoạt.  
5. **Thông báo ngoài ứng dụng:** Nếu Solution 1 sử dụng Slack/Messenger/Zalo, cần quyết định những sự kiện Solution 2 nào cũng gửi qua kênh đó để không gây quá tải.

> **Nguồn đối chiếu:** `HANARE_UXUI_Screen_Spec (1)(1).md` v1.2 (Solution 2, S07–S12, UF03–UF04, C07–C09), bộ `HANARE_DEV_SPECS/S2_F1–F3`, và tài liệu `HANARE_SOLUTION1_CORE_REQUIREMENTS.md` mới nhất. **Tài liệu này là bản dự thảo để review, chưa khẳng định source code hiện tại đã đáp ứng.**