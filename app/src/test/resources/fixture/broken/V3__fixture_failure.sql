-- 故意引用不存在的列，验证真实 MySQL 失败会阻断启动。
INSERT INTO fixture_template(missing_column) VALUES ('bad');
