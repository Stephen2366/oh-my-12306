-- 仅用于隔离库，模拟一个由数据库生成主键的模板表。
CREATE TABLE fixture_template (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    label VARCHAR(32) NOT NULL UNIQUE
);
