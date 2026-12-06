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

Các bảng được tạo tự động khi app khởi động, nhờ Flyway chạy migration `src/main/resources/db/migration/V1__init.sql`.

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

Trên IntelliJ, đặt biến môi trường trong **Run → Edit Configurations → Environment variables**, các biến cách nhau bằng dấu chấm phẩy:

```
MAIL_USERNAME=your.account@gmail.com;MAIL_PASSWORD=xxxx xxxx xxxx xxxx
```

**3. Chạy ứng dụng**

```bash
./mvnw spring-boot:run
```

Server chạy tại `http://localhost:8080`. Swagger UI nằm tại `http://localhost:8080/swagger-ui.html`.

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

**Yêu cầu đăng nhập**

| Method | Endpoint | Mô tả |
|---|---|---|
| GET | `/api/me` | Thông tin tài khoản hiện tại |
| POST | `/api/me/password` | Đổi mật khẩu |
| POST | `/api/me/logout-all` | Đăng xuất khỏi mọi thiết bị |
| GET | `/api/me/notification-settings` | Xem cài đặt thông báo (chưa lưu thì cả ba công tắc đều bật) |
| PUT | `/api/me/notification-settings` | Bật hoặc tắt thông báo qua email, trong ứng dụng và gợi ý việc làm |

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

**Chỉ CANDIDATE**

| Method | Endpoint | Mô tả |
|---|---|---|
| GET | `/api/candidate/profile` | Xem hồ sơ ứng viên của mình (`404 CANDIDATE_PROFILE_NOT_FOUND` nếu chưa tạo) |
| PUT | `/api/candidate/profile` | Tạo (lần đầu) hoặc sửa họ tên, tiêu đề, số điện thoại, địa chỉ |
| GET | `/api/candidate/preferences` | Xem nguyện vọng việc làm (chưa khai báo thì trả giá trị mặc định) |
| PUT | `/api/candidate/preferences` | Lưu vị trí mong muốn, nơi làm việc, loại hình, lương tối thiểu, hình thức làm việc |
| POST | `/api/candidate/resumes` | Tải CV lên (`multipart/form-data`, part `file`; PDF hoặc DOCX, tối đa 5 MB, tối đa 10 CV). CV trùng nội dung vẫn lưu, kèm `duplicateOf` |
| GET | `/api/candidate/resumes?page=&size=` | Danh sách CV, CV mặc định đứng đầu |
| GET | `/api/candidate/resumes/{id}/file` | Link xem hoặc tải file CV, hết hạn sau 5 phút |
| PATCH | `/api/candidate/resumes/{id}/default` | Đặt CV mặc định |
| DELETE | `/api/candidate/resumes/{id}` | Xóa mềm CV; xóa CV mặc định thì CV mới nhất còn lại thành mặc định |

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
├── common/        Kiểu dùng chung (ApiResponse) và tiện ích (TokenUtils, SlugUtils)
├── config/        Cấu hình Security, OpenAPI, AppProperties
├── controller/    REST controller
├── dto/           Request và response (auth, admin, category, skill)
├── entity/        Entity JPA và enum
├── exception/     ApiException và xử lý lỗi toàn cục
├── repository/    Spring Data JPA repository
├── security/      JWT service và filter xác thực
└── service/       Nghiệp vụ, gửi email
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

- [x] Giai đoạn 1: xác thực và phân quyền (đã cài đặt, đã kiểm thử đăng ký, xác thực email, đăng nhập và `/api/me`)
- [x] Giai đoạn 2: danh mục nghề, kỹ năng, doanh nghiệp, duyệt doanh nghiệp, hồ sơ nhà tuyển dụng (UC-07 đến UC-11)
- [x] Giai đoạn 3: hồ sơ ứng viên, nguyện vọng việc làm, cài đặt thông báo (UC-12 đến UC-14)
- [x] Giai đoạn 4: quản lý CV, lưu file trên Cloudinary (UC-15 đến UC-18)
- [ ] Giai đoạn 5 đến 11: chưa bắt đầu

CORS chỉ cho phép các origin trong `APP_CORS_ALLOWED_ORIGINS` gọi `/api/**`. Khi deploy, đặt biến này và `APP_FRONTEND_URL` bằng domain thật của frontend.
