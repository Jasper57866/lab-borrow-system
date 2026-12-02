-- 给应用建一个只操作 lab_borrow 库的低权限账号，不要再让应用直接用 root。
--
-- 用法（在 labborrow 目录下）：
--   mysql -h 127.0.0.1 -u root -p < db/create-app-user.sql
--
-- 跑之前请把下面的密码换成你自己的强密码，然后用环境变量覆盖配置：
--   setx DB_USERNAME labborrow
--   setx DB_PASSWORD "换成和上面一样的密码"
-- 注意：setx 只对新开的终端 / 重启后的 IDEA 生效，改完要重启应用。
--
-- 这里用 mysql_native_password，是因为本机 root 账号用的就是它，且应用连本地库不开 SSL；
-- 如果将来升级到 MySQL 8.4+（该插件被移除），改成默认的 caching_sha2_password，
-- 并在连接串上补 &allowPublicKeyRetrieval=true（或启用 SSL）。

CREATE USER IF NOT EXISTS 'labborrow'@'localhost' IDENTIFIED WITH mysql_native_password BY 'ChangeMe_labborrow_2026';

-- 只给业务库的增删改查，不给 DDL、不给其它库
GRANT SELECT, INSERT, UPDATE, DELETE ON lab_borrow.* TO 'labborrow'@'localhost';

FLUSH PRIVILEGES;
