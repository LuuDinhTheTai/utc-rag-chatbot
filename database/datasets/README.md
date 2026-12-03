# Dataset ngành đào tạo UTC (GHA)

File `utc-gha-2026-admissions.json` bổ sung 54 mã đăng ký, chỉ tiêu, phương thức
và tổ hợp từ đề án UTC. Tạo lại SQL bằng `python database/scripts/build_utc_module_seed.py`
hoặc dùng `--check` để kiểm tra file đã sinh. Seed 013 chạy sau seed danh mục và
không thêm bảng.

- Tài khoản mẫu có 5 vai trò và dùng địa chỉ `example.invalid`. Đặt
  `SEED_DEMO_ACCOUNTS=true` trong `.env` của môi trường local rồi chạy
  `docker compose up -d` để bật đăng nhập demo. Mật khẩu chung là `UtcDemo2026!`.
  Các email lần lượt là `seed-admin@example.invalid`, `seed-student@example.invalid`,
  `seed-staff_editor@example.invalid`, `seed-staff_reviewer@example.invalid`
  và `seed-tech_operator@example.invalid`.
  Tắt cờ chỉ ngừng kích hoạt khi seed lại. Có thể khóa các tài khoản đã bật qua API quản trị.
- Tuyển sinh có đợt 1, 54 lựa chọn, 4 phương thức và tổ hợp theo đề án. Điểm từ danh
  mục tổng hợp vẫn nằm ở `displayed_cutoff`.
- Trắc nghiệm Holland có 18 câu tự soạn, 5 mức trả lời, 6 nhóm và gợi ý ngành UTC.
- Tính điểm PT1/PT2 dùng công thức chung, trừ Ngôn ngữ Anh. PT3/PT4 nhận điểm
  đã quy đổi về thang 30. Người dùng nhập điểm cộng và ưu tiên đã xác định.
- Có hướng dẫn đăng ký, lịch nhận hồ sơ và ba mục học phí, lệ phí, học bổng.

Các module công khai dùng chung một bản ghi nội bộ để đáp ứng khóa ngoại và
quy trình xuất bản hiện có. Seed không thu thập dữ liệu cá nhân.

Nguồn: https://unipath.vn/truong/truong-dai-hoc-giao-thong-van-tai-GHA/nganh-dao-tao

Snapshot ngày 03/12/2026 gồm **54 chương trình** mà UniPath hiển thị cho năm 2026,
bao gồm chuyên ngành, chương trình chất lượng cao và tiên tiến có mã riêng.
Mã gốc được giữ nguyên, kể cả khoảng trắng và hậu tố. Đây không phải 54 ngành gốc khác nhau.

## Các file có thể chuyển sang máy khác

- `unipath-gha.raw.json`: 54 card lấy trực tiếp từ DOM sau khi bấm “Hiện thêm”.
- `unipath-gha.json`: dữ liệu chuẩn hóa, URL từng chương trình, thời điểm
  lấy dữ liệu, SHA-256 snapshot, chỉ tiêu, học phí VND/năm, phương thức và tổ hợp.
- `../init/011-program-offering-details.sql`: thêm thông tin vào `program_offerings`,
  chuyển dữ liệu khỏi bảng nguồn cũ và xóa bảng/view nguồn đó nếu đã tồn tại.
- `../init/012-seed-unipath-gha.sql`: seed SQL tự chứa toàn bộ dataset, không cần Internet,
  Python hoặc trình duyệt khi khởi chạy database.

UniPath là nguồn tổng hợp; năm và số liệu được giữ theo nhãn của trang tại thời điểm
crawl, chưa được đối chiếu với thông báo chính thức của UTC. Các nhóm như “Sư phạm”
cho Ngôn ngữ Anh cũng là nhãn của UniPath, được lưu dưới mã `UNIPATH_*`.
Học phí thiếu được lưu `null`. Điểm trong `metadata.displayed_cutoff` là điểm đang
hiển thị trên card THPT, không được nhân thành điểm riêng cho từng tổ hợp.
Danh sách tổ hợp và phương thức là các danh sách độc lập; không suy diễn tích tổ hợp.
Không tạo học phần, số tín chỉ, thời gian đào tạo hoặc tài liệu chính thức giả.

## Seed tự động bằng Docker

Chạy từ thư mục gốc dự án:

```sh
docker compose up -d --build
```

Database mới chạy các file `init` theo thứ tự. Dịch vụ một lần `database-seed` cũng
chạy schema bổ sung và seed trước backend, nên **volume đã có dữ liệu cũng được cập nhật**.
Trạng thái `database-seed: Exited (0)` là thành công. PostgreSQL và backend vẫn chạy.
Seed chạy lại không tạo trùng chương trình/đợt đào tạo, giữ nguyên ID và các
tên/phân loại đã được biên tập trong database. Các trường thông tin còn thiếu được
điền từ dataset; các giá trị đã có được giữ nguyên để bảo toàn chỉnh sửa thủ công.

Dataset được lưu cùng mã nguồn nên máy khác clone dự án sẽ seed được 54 bản ghi
mà không cần chuyển Docker volume. Các dữ liệu nhập riêng khác vẫn cần backup.
Không xóa volume để cập nhật dataset.

Chạy lại seed độc lập (database đang chạy):

```sh
docker compose run --rm database-seed
```

API công khai:

```text
GET http://localhost:8080/api/v1/programs?campus_code=GHA&year=2026&limit=100
GET http://localhost:8080/api/v1/program-offerings?campus_code=GHA&year=2026&limit=100
```

Không có bảng nguồn riêng. Dữ liệu được lưu trực tiếp trong `programs`,
`program_offerings`, `campuses` và `academic_fields`.
API offerings trả thêm `quota`, `tuition_min_vnd`, `tuition_max_vnd`,
`admission_methods`, `combination_codes`, `program_tags` và `displayed_cutoff`.
API programs/offerings không trả thông tin nguồn. URL/thời điểm crawl chỉ được
giữ trong file dataset để có thể tái tạo seed, không lưu thành bản ghi nguồn trong DB.
`listed` đánh dấu chương trình được hiển thị trong danh mục. Bản ghi biên tập mới
chưa có chương trình học được duyệt và chưa được đánh dấu listed vẫn không công khai.
Endpoint curriculum vẫn trả 404 nếu chưa có chương trình học chính thức.
Không đưa điểm tổng hợp UniPath vào bảng `admission_cutoffs` hoặc dữ liệu RAG đã xác minh.

## Cập nhật snapshot

Chỉ bước crawl lại cần Playwright/Chromium, dùng môi trường Python riêng:

```sh
python -m venv .build-cache/unipath-venv
# Windows:
.build-cache/unipath-venv/Scripts/python -m pip install playwright
.build-cache/unipath-venv/Scripts/python -m playwright install chromium
.build-cache/unipath-venv/Scripts/python database/scripts/crawl_unipath.py
python database/scripts/build_unipath_seed.py
```

Nếu trang từ chối truy cập hoặc chưa tải đủ 54 card, crawler dừng và giữ snapshot cũ.
Không cần crawl lại để dùng seed. Nếu nguồn thay đổi năm hoặc số lượng chương trình,
cần cập nhật hợp đồng dataset và kiểm thử trước khi thay snapshot.

Kiểm tra offline, không cần thư viện ngoài Python:

```sh
python database/scripts/build_unipath_seed.py --check
python -m unittest discover -s database/tests -v
```

Kiểm thử PostgreSQL và API trên database tạm:

```powershell
powershell -ExecutionPolicy Bypass -File backend/scripts/test.ps1
```
