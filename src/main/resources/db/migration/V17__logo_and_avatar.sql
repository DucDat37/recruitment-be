-- Logo công ty (UC-09) và ảnh đại diện ứng viên.
-- companies.logo_key (có từ V1) giữ Cloudinary public_id để xoá ảnh cũ; logo_url là URL công khai trả về cho client.
ALTER TABLE companies
  ADD COLUMN logo_url VARCHAR(600) NULL;

ALTER TABLE candidate_profiles
  ADD COLUMN avatar_key VARCHAR(600) NULL,
  ADD COLUMN avatar_url VARCHAR(600) NULL;
