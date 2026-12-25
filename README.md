# Recruitment BE

Backend của hệ thống tuyển dụng tích hợp AI phân tích CV và gợi ý việc làm (đồ án tốt nghiệp).

## Tài liệu dự án

Tài liệu dùng chung cho Backend, Frontend, AI và thiết kế nằm tại [recruitment-docs](https://github.com/yopaz-ducdt/recruitment-docs). Xem [đặc tả API](https://github.com/yopaz-ducdt/recruitment-docs/blob/main/docs/api_specifications.md), [kiến trúc hệ thống](https://github.com/yopaz-ducdt/recruitment-docs/blob/main/docs/system_architecture.md), [database schema](https://github.com/yopaz-ducdt/recruitment-docs/blob/main/docs/database_schema.md) và [roadmap](https://github.com/yopaz-ducdt/recruitment-docs/blob/main/docs/project_roadmap_and_decisions.md).

## Công nghệ sử dụng

- Java 21, Spring Boot 4.1.1
- Spring Web MVC, Spring Data JPA (Hibernate 7), Spring Security, Spring Validation
- MySQL 8.0, Flyway (quản lý migration)
- JWT với thư viện jjwt 0.12.6, mã hóa mật khẩu bằng BCrypt
- Gửi email qua Gmail SMTP
- springdoc-openapi (Swagger UI)
- Lombok

## Yêu cầu môi trường

- JDK 21
- MySQL 8.0.16 trở lên
- Maven không cần cài sẵn, dự án có sẵn `mvnw`
- Tài khoản Gmail và mật khẩu ứng dụng (App Password), nếu muốn gửi email thật

## Cài đặt và chạy

**1. Tạo database**

```sql
CREATE DATABASE recruitment_db CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
```

Flyway tự chạy các migration trong `src/main/resources/db/migration/` (từ `V1__init.sql` đến `V16__evaluation_results.sql`) khi app khởi động. Không sửa file migration đã có, chỉ thêm file `V<số>__<mô tả>.sql` mới.

**2. Cấu hình biến môi trường**

Cấu hình nằm trong `src/main/resources/application.yaml`. Các giá trị nhạy cảm được đọc từ biến môi trường:

| Biến | Ý nghĩa | Mặc định |
|---|---|---|
| `DB_URL` | JDBC URL của MySQL/TiDB; khi deploy đặt host, port, database và TLS theo nhà cung cấp | `jdbc:mysql://localhost:3306/recruitment_db?...` |
| `DB_USERNAME` | Tài khoản MySQL | `root` |
| `DB_PASSWORD` | Mật khẩu MySQL | **Bắt buộc**, không có giá trị mặc định |
| `JWT_SECRET` | Khóa ký JWT, dạng base64, tối thiểu 256 bit (ví dụ tạo bằng `openssl rand -base64 48`) | **Bắt buộc**, không có giá trị mặc định |
| `MAIL_USERNAME` | Địa chỉ Gmail dùng để gửi email | Trống |
| `MAIL_PASSWORD` | Mật khẩu ứng dụng của Gmail | Trống |
| `APP_MAIL_MODE` | `smtp` để gửi email thật, `log` để chỉ ghi nội dung ra console | `smtp` |
| `APP_FRONTEND_URL` | Địa chỉ frontend, dùng để tạo link trong email xác thực và đặt lại mật khẩu | `http://localhost:5173` |
| `APP_CORS_ALLOWED_ORIGINS` | Các origin được phép gọi API từ trình duyệt, cách nhau bằng dấu phẩy, không có `/` ở cuối | `http://localhost:5173` |
| `CLOUDINARY_URL` | Tài khoản Cloudinary lưu file CV, dạng `cloudinary://<api_key>:<api_secret>@<cloud_name>` (lấy ở Settings → API Keys). Gói Free cần bật "Allow delivery of PDF and ZIP files" trong Settings → Security | Trống: app vẫn chạy, chỉ API tải CV và xem CV trả 503 |

Các cột `DATETIME` lưu giờ Việt Nam. Dockerfile đã đặt sẵn múi giờ này cho JVM; nếu chạy trực tiếp trên máy ở múi giờ khác, thêm tham số JVM `-Duser.timezone=Asia/Ho_Chi_Minh`.

Trên IntelliJ, đặt biến môi trường trong **Run → Edit Configurations → Environment variables**, các biến cách nhau bằng dấu chấm phẩy:

```
MAIL_USERNAME=your.account@gmail.com;MAIL_PASSWORD=xxxx xxxx xxxx xxxx
```

**3. Chạy ứng dụng**

```bash
./mvnw spring-boot:run
```

Server chạy tại `http://localhost:8080`. Swagger UI nằm tại `http://localhost:8080/swagger-ui.html`.

**4. Worker AI**

Phân tích CV, tạo vector, matching và số liệu đánh giá do worker `recruitment-ai` (repo riêng) thực hiện. Worker đọc cùng database với backend. Nếu không chạy worker, CV sẽ không có kỹ năng trích xuất và gợi ý việc làm sẽ không được tính. Cách chạy worker xem README của `recruitment-ai`.

## Xác thực và phân quyền

- Access token (JWT) có hạn 15 phút, gửi trong header `Authorization: Bearer <token>`.
- Refresh token có hạn 14 ngày, được xoay vòng mỗi lần làm mới. Nếu một refresh token đã thu hồi bị gửi lại, toàn bộ phiên của người dùng đó sẽ bị thu hồi.
- Các vai trò: `CANDIDATE`, `RECRUITER`, `ADMIN`. Không thể đăng ký vai trò `ADMIN` qua API.
- Đăng nhập sai 5 lần liên tiếp sẽ khóa tạm thời tài khoản 15 phút.
- Người dùng phải xác thực email trước khi đăng nhập.
- Xác thực email bằng mã 6 chữ số gửi qua email, có hạn 15 phút và bị vô hiệu hóa sau 5 lần nhập sai. Link đặt lại mật khẩu có hạn 30 phút. Mỗi mã/token chỉ dùng được một lần.

## API hiện có

**Công khai**

| Method | Endpoint | Mô tả |
|---|---|---|
| POST | `/api/auth/register` | Đăng ký tài khoản, gửi email xác thực |
| POST | `/api/auth/verify-email` | Xác thực email bằng mã 6 chữ số |
| POST | `/api/auth/resend-verification` | Gửi lại mã xác thực |
| POST | `/api/auth/login` | Đăng nhập, trả về access token và refresh token |
| POST | `/api/auth/refresh` | Làm mới cặp token |
| POST | `/api/auth/logout` | Đăng xuất (thu hồi refresh token) |
| POST | `/api/auth/forgot-password` | Gửi email đặt lại mật khẩu |
| POST | `/api/auth/reset-password` | Đặt lại mật khẩu bằng token |
| GET | `/api/categories` | Cây danh mục nghề (tối đa 2 cấp) |
| GET | `/api/skills?q=&limit=` | Tìm kỹ năng theo tên hoặc bí danh (mặc định 20, tối đa 50) |
| GET | `/api/jobs` | Tìm tin tuyển dụng đang đăng (UC-27). Nếu gửi kèm token, lượt xem của ứng viên được ghi nhận |
| GET | `/api/jobs/{id}` | Chi tiết tin tuyển dụng (UC-28) |
| GET | `/api/public/stats` | Số liệu thị trường công khai: tin mới trong 24 giờ, tin đang mở, công ty đang tuyển, xu hướng 30 ngày, ngành nghề, tin mới nhất. Cache 5 phút (UC-52) |

**Yêu cầu đăng nhập**

| Method | Endpoint | Mô tả |
|---|---|---|
| GET | `/api/me` | Thông tin tài khoản hiện tại |
| POST | `/api/me/password` | Đổi mật khẩu |
| POST | `/api/me/logout-all` | Đăng xuất khỏi mọi thiết bị |
| GET | `/api/me/notification-settings` | Xem cài đặt thông báo (chưa lưu thì cả ba công tắc đều bật) |
| PUT | `/api/me/notification-settings` | Bật hoặc tắt thông báo qua email, trong ứng dụng và gợi ý việc làm |
| GET | `/api/me/notifications` | Danh sách thông báo trong ứng dụng |
| GET | `/api/me/notifications/unread-count` | Số thông báo chưa đọc |
| PATCH | `/api/me/notifications/{id}/read` | Đánh dấu một thông báo đã đọc |
| PATCH | `/api/me/notifications/read-all` | Đánh dấu tất cả thông báo đã đọc |
| POST | `/api/reports` | Báo cáo tin tuyển dụng, công ty hoặc người dùng vi phạm (UC-44). Không tự báo cáo chính mình (400), mỗi đối tượng chỉ báo cáo một lần (409) |

Tắt `emailEnabled` thì không nhận email nghiệp vụ (kết quả duyệt công ty, yêu cầu gia nhập). Email mã xác thực và đặt lại mật khẩu vẫn luôn được gửi.

**Chỉ RECRUITER**

| Method | Endpoint | Mô tả |
|---|---|---|
| POST | `/api/companies` | Đăng ký công ty (trạng thái `PENDING`) và trở thành `OWNER` của công ty |
| GET | `/api/companies/me` | Xem công ty mình đang thuộc, kèm vai trò `myRole` |
| PUT | `/api/companies/me` | Sửa thông tin công ty (chỉ `OWNER` và `ADMIN` của công ty) |
| GET | `/api/recruiter/profile` | Xem hồ sơ nhà tuyển dụng của mình, kèm công ty đang thuộc |
| PUT | `/api/recruiter/profile` | Sửa họ tên, chức danh, số điện thoại |
| GET | `/api/recruiter/companies?q=&limit=` | Tìm công ty đã duyệt theo tên hoặc mã số thuế (tối thiểu 2 ký tự) |
| POST | `/api/recruiter/join-requests` | Gửi yêu cầu gia nhập công ty đã duyệt |
| GET | `/api/recruiter/join-requests` | Xem các yêu cầu gia nhập đã gửi |
| POST | `/api/recruiter/join-requests/{id}/cancel` | Huỷ yêu cầu gia nhập đang chờ duyệt |
| GET | `/api/companies/me/join-requests` | Danh sách yêu cầu gửi tới công ty (chỉ `OWNER` và `ADMIN` của công ty) |
| POST | `/api/companies/me/join-requests/{id}/approve` | Chấp nhận yêu cầu, người gửi trở thành `MEMBER` |
| POST | `/api/companies/me/join-requests/{id}/reject` | Từ chối yêu cầu, có thể kèm lý do |
| GET | `/api/companies/me/members` | Danh sách thành viên công ty (chỉ `OWNER` và `ADMIN` của công ty) |
| PATCH | `/api/companies/me/members/{userId}/role` | Đổi vai trò thành viên giữa `ADMIN` và `MEMBER` (chỉ `OWNER`) |
| POST | `/api/recruiter/jobs` | Tạo tin tuyển dụng (nháp) |
| GET | `/api/recruiter/jobs` | Danh sách tin của mình |
| GET | `/api/recruiter/jobs/{id}` | Chi tiết tin của mình |
| PUT | `/api/recruiter/jobs/{id}` | Sửa tin |
| PUT | `/api/recruiter/jobs/{id}/skills` | Gán kỹ năng yêu cầu cho tin |
| PATCH | `/api/recruiter/jobs/{id}/status` | Đăng, tạm dừng, mở lại hoặc đóng tin |
| GET | `/api/recruiter/jobs/{jobId}/applications` | Đơn ứng tuyển của một tin, kèm điểm phù hợp, sắp xếp theo điểm giảm dần |
| GET | `/api/recruiter/jobs/{jobId}/matches` | Ứng viên đã bật cho phép xem (`discoverable`), chưa ứng tuyển vào tin, có điểm phù hợp đạt ngưỡng |
| PATCH | `/api/recruiter/applications/{id}/status` | Chuyển trạng thái đơn: đi tiếp một bước, hoặc `REJECTED` từ mọi trạng thái đang mở |
| GET | `/api/recruiter/applications/{id}/match` | Điểm phù hợp của một đơn (`READY`, `PENDING` hoặc `UNAVAILABLE`) |
| GET | `/api/recruiter/applications/{id}/resume` | Link tải CV của đơn, hết hạn sau 5 phút |
| GET | `/api/recruiter/dashboard` | Thống kê tin và đơn ứng tuyển của chính nhà tuyển dụng (UC-52) |

**Chỉ CANDIDATE**

| Method | Endpoint | Mô tả |
|---|---|---|
| GET | `/api/candidate/profile` | Xem hồ sơ ứng viên của mình (`404 CANDIDATE_PROFILE_NOT_FOUND` nếu chưa tạo) |
| PUT | `/api/candidate/profile` | Tạo (lần đầu) hoặc sửa họ tên, tiêu đề, số điện thoại, địa chỉ, và bật/tắt cho phép nhà tuyển dụng xem (`discoverable`) |
| GET | `/api/candidate/preferences` | Xem nguyện vọng việc làm (chưa khai báo thì trả giá trị mặc định) |
| PUT | `/api/candidate/preferences` | Lưu vị trí mong muốn, nơi làm việc, loại hình, lương tối thiểu, hình thức làm việc |
| POST | `/api/candidate/resumes` | Tải CV lên (`multipart/form-data`, part `file`; PDF hoặc DOCX, tối đa 5 MB, tối đa 10 CV). CV trùng nội dung vẫn lưu, kèm `duplicateOf` |
| GET | `/api/candidate/resumes?page=&size=` | Danh sách CV, CV mặc định đứng đầu |
| GET | `/api/candidate/resumes/{id}/file` | Link xem hoặc tải file CV, hết hạn sau 5 phút |
| GET | `/api/candidate/resumes/{id}/analysis` | Kết quả trích xuất của worker AI (kỹ năng, thông tin) |
| PATCH | `/api/candidate/resumes/{id}/skills` | Sửa danh sách kỹ năng trích xuất của CV |
| PATCH | `/api/candidate/resumes/{id}/default` | Đặt CV mặc định |
| DELETE | `/api/candidate/resumes/{id}` | Xóa mềm CV; xóa CV mặc định thì CV mới nhất còn lại thành mặc định |
| POST | `/api/candidate/applications` | Ứng tuyển vào một tin bằng một CV của mình (UC-34). Đã có đơn đang mở thì 409; đã rút đơn thì không ứng tuyển lại được |
| GET | `/api/candidate/applications?status=` | Danh sách đơn ứng tuyển của mình, lọc theo trạng thái |
| PATCH | `/api/candidate/applications/{id}/withdraw` | Rút đơn ứng tuyển |
| GET | `/api/candidate/applications/{id}/history` | Lịch sử đổi trạng thái của một đơn |
| POST | `/api/candidate/saved-jobs/{jobId}` | Lưu tin tuyển dụng |
| DELETE | `/api/candidate/saved-jobs/{jobId}` | Bỏ lưu tin |
| GET | `/api/candidate/saved-jobs` | Danh sách tin đã lưu |
| POST | `/api/candidate/company-follows/{companyId}` | Theo dõi công ty |
| DELETE | `/api/candidate/company-follows/{companyId}` | Bỏ theo dõi công ty |
| GET | `/api/candidate/company-follows` | Danh sách công ty đang theo dõi |
| POST | `/api/candidate/job-alerts` | Tạo thông báo việc làm mới theo tiêu chí (job alert) |
| GET | `/api/candidate/job-alerts` | Danh sách job alert |
| PATCH | `/api/candidate/job-alerts/{id}` | Sửa job alert |
| DELETE | `/api/candidate/job-alerts/{id}` | Xóa job alert |
| GET | `/api/me/recommendations` | Gợi ý việc làm theo CV mặc định. Chưa có kết quả matching thì trả `PENDING` |
| POST | `/api/me/recommendations/feedback` | Ghi nhận bấm (`CLICK`) hoặc ẩn (`DISMISS`) một gợi ý. Tin đã ẩn không xuất hiện ở các lần gợi ý sau |

File CV lưu trên Cloudinary ở chế độ riêng tư (không có link công khai), cần biến môi trường `CLOUDINARY_URL`.

**Chỉ ADMIN**

| Method | Endpoint | Mô tả |
|---|---|---|
| PATCH | `/api/admin/users/{userId}/status` | Đổi trạng thái tài khoản (`ACTIVE`, `LOCKED`, `DISABLED`) |
| POST | `/api/admin/categories` | Tạo danh mục nghề (slug tự sinh từ tên) |
| PUT | `/api/admin/categories/{id}` | Sửa tên và danh mục cha |
| DELETE | `/api/admin/categories/{id}` | Xóa danh mục không có danh mục con và chưa được tin tuyển dụng nào dùng |
| GET | `/api/admin/companies` | Danh sách công ty, lọc theo `status` và `q` (tên hoặc mã số thuế), phân trang |
| GET | `/api/admin/companies/{id}` | Chi tiết công ty, kèm chủ sở hữu và số thành viên |
| PATCH | `/api/admin/companies/{id}/status` | Duyệt, từ chối, tạm ngưng hoặc mở lại công ty (`VERIFIED`, `REJECTED`, `SUSPENDED`) |
| POST | `/api/admin/skills` | Tạo kỹ năng (tên được chuẩn hóa, không trùng tên hoặc bí danh) |
| PUT | `/api/admin/skills/{id}` | Sửa tên và nhóm kỹ năng |
| DELETE | `/api/admin/skills/{id}` | Xóa kỹ năng chưa được tin tuyển dụng hoặc CV nào dùng |
| POST | `/api/admin/skills/{id}/aliases` | Thêm bí danh cho kỹ năng |
| DELETE | `/api/admin/skills/{id}/aliases/{aliasId}` | Xóa bí danh |
| GET | `/api/admin/ai-jobs` | Danh sách tác vụ AI (xử lý CV và tin tuyển dụng) |
| POST | `/api/admin/ai-jobs/{id}/retry` | Thử lại tác vụ `FAILED`: đưa về `QUEUED` và tăng số lần thử tối đa thêm 1 |
| GET | `/api/admin/audit-logs` | Nhật ký thao tác quản trị |
| POST | `/api/admin/model-versions` | Đăng ký phiên bản mô hình |
| PATCH | `/api/admin/model-versions/{id}/status` | Đổi trạng thái phiên bản mô hình. Mỗi task chỉ có một phiên bản `ACTIVE`, phiên bản cũ phải nghỉ trước |
| GET | `/api/admin/reports` | Danh sách báo cáo vi phạm |
| PATCH | `/api/admin/reports/{id}` | Xử lý báo cáo: đổi trạng thái và ghi ghi chú của admin. Không tự động xử lý tin hay người dùng bị báo cáo |
| GET | `/api/admin/settings` | Xem các cấu hình hệ thống |
| PUT | `/api/admin/settings/{key}` | Sửa một cấu hình hệ thống, chỉ với key trong danh sách cho phép và đúng kiểu dữ liệu |
| GET | `/api/admin/dashboard` | Thống kê toàn hệ thống: người dùng, công ty, tin, đơn ứng tuyển, báo cáo đang mở, tác vụ AI lỗi, phiên bản matching đang dùng (UC-52) |
| GET | `/api/admin/evaluation` | Precision@K, Recall@K, NDCG@K của một phiên bản matching. `k` là 5, 10 hoặc 20 (mặc định 10). Không truyền `modelVersionId` thì lấy phiên bản `ACTIVE` (UC-51) |

Các key cấu hình hiện có: `site_name`, `default_job_publish_days`, `max_job_publish_days`, `max_resume_file_size_mb`, `max_active_resumes`.

### Đánh giá mô hình và thống kê

- Worker `recruitment-ai` tính Precision@K, Recall@K và NDCG@K cho từng phiên bản matching, ghi vào `evaluation_results` với K = 5, 10, 20. Backend chỉ đọc bảng này.
- Số liệu được tính lại khi bản mới nhất đã cũ hơn 24 giờ. Chỉ ứng viên đã bấm ít nhất một gợi ý được đưa vào số liệu; số ứng viên bị loại được báo riêng.
- Dashboard và thống kê công khai đếm trực tiếp từ database, cache 5 phút trong bộ nhớ của mỗi instance, nên số liệu có thể chậm tối đa 5 phút.

## Định dạng phản hồi thành công

Mọi API thành công đều trả về cùng một cấu trúc `ApiResponse`:

```json
{
  "success": true,
  "message": "Đăng nhập thành công.",
  "data": { "accessToken": "...", "refreshToken": "..." },
  "timestamp": "2026-11-27T15:00:00Z"
}
```

- `message`: thông báo bằng tiếng Việt, frontend có thể hiển thị trực tiếp.
- `data`: dữ liệu trả về; bằng `null` với các thao tác không trả dữ liệu (đăng ký, đăng xuất, đổi mật khẩu...).

## Định dạng lỗi

Lỗi không bọc trong `ApiResponse`.

Mọi lỗi trả về JSON theo cấu trúc sau:

```json
{ "code": "EMAIL_ALREADY_EXISTS", "message": "Email đã được sử dụng", "fields": null }
```

- `code`: mã lỗi để frontend xử lý.
- `message`: mô tả bằng tiếng Việt.
- `fields`: chỉ có khi lỗi validation, chứa tên trường và thông báo tương ứng.

## Cấu trúc thư mục

```
src/main/java/com/example/recruitment/
├── common/        Kiểu dùng chung (ApiResponse, TtlCache) và tiện ích (TokenUtils, SlugUtils)
├── config/        Cấu hình Security, OpenAPI, AppProperties
├── controller/    REST controller, mỗi nhóm chức năng một controller
├── dto/           Request và response, nhóm theo tính năng (auth, admin, candidate, recruiter, job, application, dashboard, evaluation...)
├── entity/        Entity JPA và enum
├── exception/     ApiException và xử lý lỗi toàn cục
├── repository/    Spring Data JPA repository
├── security/      JWT service và filter xác thực
└── service/       Nghiệp vụ, gửi email, thống kê
```

Migration CSDL nằm tại `src/main/resources/db/migration/`.

## Lưu ý bảo mật

- Không commit mật khẩu database, `JWT_SECRET`, `MAIL_PASSWORD` hoặc `CLOUDINARY_URL` lên Git. `application.yaml` chỉ đọc các giá trị này từ biến môi trường. Nếu thiếu `DB_PASSWORD` hoặc `JWT_SECRET`, app sẽ không khởi động.
- Khi `APP_MAIL_MODE=log`, log sẽ chứa link có token xác thực. Chỉ dùng chế độ này khi phát triển.

## Quy chuẩn Git & Đa Tác Nhân AI (Agent Rules)

- **Quy trình Git & Bắt buộc tạo PR**: **Tuyệt đối không commit trực tiếp vào nhánh `main`**. Mọi tính năng, sửa lỗi hay cập nhật cấu hình phải tạo nhánh riêng (`feat/<tên>`, `fix/<tên>`, `chore/<tên>`) và tạo **Pull Request (PR)** để được review và kiểm tra trước khi merge vào `main`.
- **Ngôn ngữ bắt buộc**: **Tiếng Anh 100%** cho mã nguồn Java, tên class/method/variable, chú thích code (Javadoc, inline comments), và Git commit messages theo chuẩn Conventional Commits. Riêng các thông báo hiển thị cho người dùng (`message` trong response, thông báo validation, nội dung email) vẫn viết bằng tiếng Việt.
- **Tài liệu quy chuẩn cho AI Coding Agents**:
  - [`AGENTS.md`](./AGENTS.md): Quy chuẩn trung tâm bắt buộc cho mọi AI Agent làm việc trên BE.
  - [`CODEX.md`](./CODEX.md): Chỉ dẫn dành riêng cho OpenAI Codex CLI.
  - [`CLAUDE.md`](./CLAUDE.md): Chỉ dẫn dành riêng cho Claude Code.
  - [`.cursorrules`](./.cursorrules): Cấu hình ngữ cảnh cho Cursor IDE.
  - [`.github/copilot-instructions.md`](./.github/copilot-instructions.md): Hướng dẫn cho GitHub Copilot.
  - [`.gemini/rules/be-agents-rules.md`](./.gemini/rules/be-agents-rules.md): Hướng dẫn cho Google Antigravity / Gemini.

## Trạng thái phát triển

- [x] Giai đoạn 1: xác thực và phân quyền (UC-01 đến UC-06)
- [x] Giai đoạn 2: danh mục nghề, kỹ năng, doanh nghiệp, duyệt doanh nghiệp, hồ sơ nhà tuyển dụng (UC-07 đến UC-11)
- [x] Giai đoạn 3: hồ sơ ứng viên, nguyện vọng việc làm, cài đặt thông báo (UC-12 đến UC-14)
- [x] Giai đoạn 4: quản lý CV, lưu file trên Cloudinary (UC-15 đến UC-18)
- [x] Giai đoạn 5: AI xử lý CV, kỹ năng trích xuất và sửa kết quả (UC-19 đến UC-22)
- [x] Giai đoạn 6: tin tuyển dụng (UC-23 đến UC-28)
- [x] Giai đoạn 7: matching và gợi ý việc làm (UC-29 đến UC-33)
- [x] Giai đoạn 8: ứng tuyển (UC-34 đến UC-38)
- [x] Giai đoạn 9: tương tác và thông báo (UC-39 đến UC-43)
- [x] Giai đoạn 10: kiểm duyệt và vận hành (UC-44 đến UC-49)
- [ ] Giai đoạn 11: đánh giá đồ án (UC-50 đến UC-52). Code và test đã xong trên nhánh `feat/danh-gia-do-an`, đang chờ PR và merge vào `main`.

CORS chỉ cho phép các origin trong `APP_CORS_ALLOWED_ORIGINS` gọi `/api/**`. Khi deploy, đặt biến này và `APP_FRONTEND_URL` bằng domain thật của frontend.
