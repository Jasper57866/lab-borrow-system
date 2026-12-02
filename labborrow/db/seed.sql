-- ============================================================
--  演示数据（可选）
--  用法：mysql -u root -p < db/seed.sql
--  说明：INSERT IGNORE 可重复执行，已存在的记录会被跳过
-- ============================================================

USE `lab_borrow`;

INSERT IGNORE INTO `equipment` (`id`, `name`, `model`, `category`, `status`, `total_quantity`, `remark`) VALUES
  (1, '示波器',     'DS1102Z-E', '仪器', 'AVAILABLE',   1, 'A-301 实验台'),
  (2, '万用表',     'UT61E',     '仪器', 'AVAILABLE',   3, 'A-301 抽屉'),
  (3, '3D 打印机',  'Ender-3',   '设备', 'MAINTENANCE', 1, '喷头堵塞，维修中');
