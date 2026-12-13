-- Rebrand the system name shown to users as EasyJob.
UPDATE system_settings
SET value = JSON_OBJECT('value', 'EasyJob')
WHERE setting_key = 'site_name';
