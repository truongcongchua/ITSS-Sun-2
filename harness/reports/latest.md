# Harness Solution 2 — kết quả vòng 1

Thời điểm: 2026-12-01 13:54:23 · tầng: static · yêu cầu PASS: 39/39

- BE: không chạy trong vòng này (dùng kết quả surefire còn lại, có thể cũ) · testcase=262 · fail=0
- FE: không chạy trong vòng này · testcase=250 · fail=0

| ID | Tham chiếu | Yêu cầu | Kết quả |
|---|---|---|---|
| S2-A1 | §4 điểm vào; §6.1; §8.1 | Nút `Cần giúp đỡ` ở My Tasks (S03/S04) và task trong checkpoint tuần (S06) | **PASS** |
| S2-A2 | §6.1; §8.1 | Yêu cầu giúp đỡ gửi riêng TL; người khác không xem được; không tự đổi task/deadline/điểm | **PASS** |
| S2-A3 | §6.11; §8.15 | Không rò nội dung riêng qua Workspace, Dashboard, thông báo, API | **PASS** |
| S2-B1 | §5 L1; §8.3 | Dashboard TL: click Member xem TOÀN BỘ task (tuần, tồn đọng, đã hoàn thành) | **PASS** |
| S2-B2 | §5 L1; §8.3 | Task quá hạn chưa có kết quả hợp lệ: lên đầu, tên đỏ pastel, nhãn `Quá hạn` + deadline; không đỏ task nộp đúng hạn chờ duyệt | **PASS** |
| S2-B3 | §5 L1; §8.3 | Task Member bấm `Cần giúp đỡ`: nhóm ưu tiên, vàng pastel, nhãn `Cần hỗ trợ`; vừa quá hạn vừa cần giúp = một dòng đỏ + nhãn thêm | **PASS** |
| S2-B4 | §5 L1 | Task DONE xuống cuối; SUBMITTED chờ duyệt có nhãn riêng | **PASS** |
| S2-B5 | §5 L1; §8.4 | Nút `Đưa lên Workspace` tại task hợp lệ (chỉ TL; chặn DONE/SUBMITTED/đã đăng) | **PASS** |
| S2-C1 | §3; §8.6 | Chỉ TL đăng yêu cầu; Member không tự đăng, không tự tạo điểm | **PASS** |
| S2-C2 | §5 L1-3; §8.5 | Đăng task chưa nghiệm thu: nội dung/đầu ra/deadline/độ khó/toàn bộ P_t cố định từ task gốc | **PASS** |
| S2-C3 | §4 M1 | Workspace hiển thị đủ tên, phạm vi, đầu ra, deadline, độ khó, P_t, trạng thái; mở được chi tiết | **PASS** |
| S2-C4 | §4 M2; §8.7 | Đề nghị tự nguyện: gửi/rút; chưa chọn thì chưa bàn giao; không bị trừ điểm/ghi tiêu cực | **PASS** |
| S2-C5 | §4 M2 | Chi tiết có điều kiện `Chỉ nhận điểm sau khi TL nghiệm thu`; không có nút `Nhận việc ngay` | **PASS** |
| S2-C6 | §5 L2 | TL xem người đề nghị trong Workspace với nút `Chấp thuận` / `Không chọn` | **PASS** |
| S2-C7 | §5 L2; §8.8 | Chấp thuận: cùng task_id, đổi người thực hiện, giữ người gốc & lịch sử, không nhân bản; điểm xác nhận KHÔNG đổi | **PASS** |
| S2-C8 | §5 L2-3; §8.8 | Sau bàn giao task vào My Tasks/checkpoint của Helper; KHÔNG có màn `My Support Work`; chấp thuận không điều hướng sang màn riêng | **PASS** |
| S2-C9 | §5 L1-4, L2-1; §6.7 | Chặn đăng/chấp thuận khi task DONE, SUBMITTED chờ duyệt, đã có Helper, hoặc nội dung/deadline đã đổi | **PASS** |
| S2-D1 | §5 L3-1; §8.9 | Helper nộp minh chứng bằng popup Solution 1 (S05 `Nộp kết quả` / S06) → SUBMITTED, chưa tính điểm | **PASS** |
| S2-D2 | §5 L3; §8.9 | Review chung của Solution 1: nhãn `Nhận làm thay` + Helper hiện tại + Member gốc + minh chứng + P_t; Chấp nhận/Cần sửa/Cần bổ sung | **PASS** |
| S2-D3 | §5 L3-3; §8.10; §8.12 | Duyệt đạt: task DONE, yêu cầu COMPLETED, Helper +P_t đúng một lần, người gốc không nhận, tổng quỹ ≤ 100% | **PASS** |
| S2-D4 | §5 L3-4,5; §8.11 | Chưa đạt/chưa duyệt: không đổi điểm đã xác nhận; task sửa giữ ID/quỹ/lịch sử | **PASS** |
| S2-D5 | §6.6; §8.13 | Không cộng trùng khi duyệt hai lần / hai đường API / retry | **PASS** |
| S2-D6 | §3; §6.6 | Chỉ TL/người duyệt độc lập duyệt; Helper và người nhận điểm không tự duyệt | **PASS** |
| S2-D7 | §4 M3; §8.12 | Điểm đã nhận / chưa nhận / khả năng nhận tách bạch; M3 hiện `Chưa tính điểm — chờ nghiệm thu` | **PASS** |
| S2-D8 | §6.8 | Helper không thể tiếp tục: có quyết định xử lý và lịch sử; không tự chuyển, không tự thu hồi điểm đã xác nhận | **PASS** |
| S2-D9 | §6.9 | Người gốc quay lại không tự giành lại task đã bàn giao | **PASS** |
| S2-D10 | §6.10; §8.15; §9.2 | Mất liên lạc: không tự ép ai nhận; chuyển điểm khi người gốc không xác nhận để PO chốt (ghi rõ trong tài liệu) | **PASS** |
| S2-D11 | §8.14 | Người gốc và Helper kiểm tra được lịch sử bàn giao theo quyền | **PASS** |
| S2-D12 | §6.12 | Bàn giao không sửa ngược snapshot/kết quả checkpoint kỳ trước | **PASS** |
| S2-Z1 | Đợt kiểm thử Tester/Hacker | Mọi lỗi trong docs/BUG_REPORT.md đã sửa và được tích [x] (không còn lỗi mở) | **PASS** |
| S2-Z2 | Rà soát lộ khóa / secret | Không có secret mặc định trong cấu hình đóng gói vào jar; CSDL dev không mở ra mạng ngoài loopback | **PASS** |
| S2-D13 | §7 | Thông báo dẫn về đúng task/yêu cầu/hàng đợi; không có màn đích S10/S11 riêng | **PASS** |
| S2-G1 | §1; §5 L3; §6.3 | Điểm đúng người khi phương án điểm được khóa SAU khi đăng hoặc SAU bàn giao | **PASS** |
| S2-G2 | §6.11 | Ghi chú xử lý riêng của TL không lộ qua kế hoạch/task cho người ngoài cuộc | **PASS** |
| S2-G3 | §5 L2-1, L2-6 | Phạm vi/hạn đổi thì phải xác nhận lại; hạn đã qua phải chốt deadline mới trước khi bàn giao | **PASS** |
| S2-G4 | §6.8 | TL kết thúc được bàn giao của Helper im lặng, có lý do và lịch sử | **PASS** |
| S2-G5 | §5 L2 | `Không chọn` được lưu ở server; `Đã có người nhận` xem được trên Workspace | **PASS** |
| S2-G6 | §5 L1; §8.4 | `Đưa lên Workspace` luôn chọn sẵn đúng task, kể cả khi dữ liệu chưa tải xong | **PASS** |
| S2-G7 | §7 dễ hiểu, responsive | Lỗi giao diện đợt tester: hộp thoại không báo lỗi sớm; nhãn điểm/nguồn/bản duyệt đúng trạng thái; ô hạn vòng sau rõ ràng; nhãn dài không bị cắt | **PASS** |

## Chứng cứ theo yêu cầu

### S2-A1 — PASS
- FE tag [S2-A1] x5
- grep present 'Cần giúp đỡ' in FE/src/i18n/vi.ts

### S2-A2 — PASS
- BE SupportTest#assigneeSendsPrivateRequestAndOnlyTheLeadIsNotifiedWithoutPrivateContent
- BE SupportTest#requestIsReadableOnlyBySenderAndLeadAndNeverLeaksElsewhere
- BE tag S2_A2 x1

### S2-A3 — PASS
- BE NotificationTest#openNeverExposesAPrivateSupportRequestToOtherMembers
- BE tag S2_A3 x1

### S2-B1 — PASS
- BE tag S2_B1 x1
- FE tag [S2-B1] x1

### S2-B2 — PASS
- BE tag S2_B2 x1
- FE tag [S2-B2] x1
- grep present 'Quá hạn' in FE/src/i18n/vi.ts

### S2-B3 — PASS
- BE tag S2_B3 x1
- FE tag [S2-B3] x1
- grep present 'Cần hỗ trợ' in FE/src/i18n/vi.ts

### S2-B4 — PASS
- BE tag S2_B4 x1
- FE tag [S2-B4] x1

### S2-B5 — PASS
- BE tag S2_B5 x1
- FE tag [S2-B5] x2
- grep present 'Đưa lên Workspace' in FE/src/i18n/vi.ts

### S2-C1 — PASS
- BE HelpFlowTest#memberCannotPublishAndLeadInputIsValidated
- FE tag [S2-C1] x1

### S2-C2 — PASS
- BE HelpFlowTest#leadPublishesWholeTaskAtTheLockedPriceAndHoldsItWithOneReservation
- BE PointsAcceptanceTest#publishedPriceNeverChangesWhenDifficultyChangesAndReviewIsBlockedWhileTheRequestHoldsTheFund

### S2-C3 — PASS
- FE tag [S2-C3] x1

### S2-C4 — PASS
- BE HelpFlowTest#offersAreVoluntaryWithdrawableAndNeedReconfirmationAfterAnImportantEdit
- BE tag S2_C4 x1

### S2-C5 — PASS
- FE tag [S2-C5] x3
- grep absent 'Nhận việc ngay' in FE/src/i18n/vi.ts

### S2-C6 — PASS
- FE tag [S2-C6] x3

### S2-C7 — PASS
- BE HelpFlowTest#acceptingAnOfferHandsOverExecutorAndWholePriceInOneTransactionWithoutWritingTheLedger
- BE tag S2_C7 x1

### S2-C8 — PASS
- BE tag S2_C8 x1
- FE tag [S2-C8] x3
- grep absent 'S10-HelpExecution' in FE/src/app/router.tsx
- grep absent 'S11-Review' in FE/src/app/router.tsx
- grep absent 'paths\.helpWork' in FE/src/pages/S09-HelpDetail/index.tsx

### S2-C9 — PASS
- BE HelpFlowTest#onlyUnsubmittedOrReworkTasksCanBeHandedOver
- BE HelpFlowTest#openOfferRequiresReconfirmationAfterCarryoverAndUsesTheTargetRound

### S2-D1 — PASS
- BE HelpFlowTest#helperCheckpointUsesSharedSubmissionAndHandoffInvalidatesOnlyUnsentDraftItems
- BE tag S2_D1 x4
- FE tag [S2-D1] x1

### S2-D2 — PASS
- FE tag [S2-D2] x2
- grep present 'Nhận làm thay' in FE/src/i18n/vi.ts

### S2-D3 — PASS
- BE HelpFlowTest#helperSubmissionThenAcceptedReviewConfirmsOneContributionAndWritesOneAward
- BE PointsAcceptanceTest#transferTakeOverApproveAllKeepsTotalAtOneHundredPercentAndUnfinishedWorkStaysBelow

### S2-D4 — PASS
- BE HelpFlowTest#revisionRequestedKeepsPriceAndAfterCarryoverHelperResubmitsWithoutANewFund
- BE tag S2_D4 x1

### S2-D5 — PASS
- BE PointsAcceptanceTest#concurrentAndRepeatedApprovalsNeverPayTheSameTaskTwice
- BE PointQueryTest#acceptedResultWritesExactlyOneAwardAndRepeatedApprovalDoesNotPayTwice

### S2-D6 — PASS
- BE HelpFlowTest#leadsOwnTaskNeedsTheIndependentApproverAsResultApprover
- BE tag S2_D6 x1

### S2-D7 — PASS
- BE PointQueryTest#meBeforeAndAfterActivationDistinguishesInitialConfirmedPendingAndPotential
- FE tag [S2-D7] x2
- grep present 'Chưa tính điểm — chờ nghiệm thu' in FE/src/i18n/vi.ts

### S2-D8 — PASS
- BE HelpFlowTest#helperCanReportUnableAndLeadResolvesByResumingCancellingOrReopening
- FE tag [S2-D8] x2

### S2-D9 — PASS
- BE tag S2_D9 x1

### S2-D10 — PASS
- BE tag S2_D10 x1
- doc 'PO-02' in docs/SOLUTION2_CONFORMANCE.md

### S2-D11 — PASS
- BE tag S2_D11 x1
- FE tag [S2-D11] x3

### S2-D12 — PASS
- BE tag S2_D12 x1

### S2-Z1 — PASS
- grep absent '^- \[ \]' in docs/BUG_REPORT.md

### S2-Z2 — PASS
- BE JwtSecretTest#noConfigShippedInTheJarCarriesAnyNonEmptyDefaultSecret
- grep absent '^\s*-\s*"5432:5432"' in docker-compose.yml

### S2-D13 — PASS
- BE NotificationTest#targetsFollowTheScreenTableOfTheContract
- FE tag [S2-D13] x4

### S2-G1 — PASS
- BE tag au01_ x2
- BE tag au02_ x1

### S2-G2 — PASS
- BE tag au04_ x2

### S2-G3 — PASS
- BE tag au03_ x3
- BE tag au08_ x2
- FE tag [R2-1] x9

### S2-G4 — PASS
- BE tag au06_ x3
- FE tag [R2-4] x4

### S2-G5 — PASS
- BE tag au18_ x1
- BE tag be06_ x1
- FE tag [R2-2] x3
- FE tag [R2-3] x1

### S2-G6 — PASS
- FE tag [UI-01] x1
- FE tag [UI-02] x1

### S2-G7 — PASS
- FE tag [UI-04] x1
- FE tag [UI-05] x1
- FE tag [UI-06] x2
- FE tag [UI-09] x1
- FE tag [T-04] x2
- grep absent 'text-overflow' in FE/src/components/StatusChip/StatusChip.module.css
