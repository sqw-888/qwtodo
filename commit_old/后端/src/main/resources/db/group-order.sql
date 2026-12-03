-- 仅新增外部平台拼单表，不修改既有商城订单和用户数据。
CREATE TABLE IF NOT EXISTS campus_group_order (
    id VARCHAR(36) PRIMARY KEY,
    owner_id INT NOT NULL,
    shop_name VARCHAR(80) NOT NULL,
    demand VARCHAR(1000) NOT NULL,
    pickup_point VARCHAR(120) NOT NULL,
    status VARCHAR(16) NOT NULL DEFAULT 'OPEN',
    meituan_url VARCHAR(2048) NOT NULL DEFAULT '',
    taobao_url VARCHAR(2048) NOT NULL DEFAULT '',
    draft_actual_amount DECIMAL(6,2) NULL,
    draft_order_tail VARCHAR(32) NULL,
    ordered_platform VARCHAR(16) NULL,
    actual_amount DECIMAL(6,2) NULL,
    order_tail VARCHAR(32) NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_group_status_created (status, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 截止时间单独保存，已有拼单表无需ALTER或重建。
CREATE TABLE IF NOT EXISTS campus_group_collection (
    group_id VARCHAR(36) PRIMARY KEY,
    image_png MEDIUMBLOB NOT NULL,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_collection_group FOREIGN KEY (group_id) REFERENCES campus_group_order(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS campus_group_plan (
    group_id VARCHAR(36) PRIMARY KEY,
    deadline DATETIME NULL,
    CONSTRAINT fk_group_plan_order FOREIGN KEY (group_id) REFERENCES campus_group_order(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS campus_group_selection (
    id VARCHAR(36) PRIMARY KEY,
    group_id VARCHAR(36) NOT NULL,
    user_id INT NOT NULL,
    name VARCHAR(80) NOT NULL,
    specification VARCHAR(120) NOT NULL DEFAULT '',
    quantity INT NOT NULL,
    unit_price DECIMAL(6,2) NOT NULL,
    version INT NOT NULL DEFAULT 1,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_selection_group (group_id, created_at),
    CONSTRAINT fk_selection_order FOREIGN KEY (group_id) REFERENCES campus_group_order(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS campus_group_bill (
    id VARCHAR(36) PRIMARY KEY,
    group_id VARCHAR(36) NOT NULL,
    version INT NOT NULL,
    status VARCHAR(32) NOT NULL,
    actual_amount DECIMAL(6,2) NOT NULL,
    discount_amount DECIMAL(6,2) NOT NULL,
    delivery_fee DECIMAL(6,2) NOT NULL,
    receiving_instructions VARCHAR(300) NOT NULL DEFAULT '',
    reconciliation_started BOOLEAN NOT NULL DEFAULT FALSE,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY uk_group_bill_version (group_id, version),
    CONSTRAINT fk_group_bill_order FOREIGN KEY (group_id) REFERENCES campus_group_order(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS campus_group_bill_share (
    bill_id VARCHAR(36) NOT NULL,
    user_id INT NOT NULL,
    display_name VARCHAR(80) NOT NULL,
    items_text TEXT NOT NULL,
    food_amount DECIMAL(6,2) NOT NULL,
    packaging_amount DECIMAL(6,2) NOT NULL,
    discount_share DECIMAL(6,2) NOT NULL,
    delivery_share DECIMAL(6,2) NOT NULL,
    payable_amount DECIMAL(6,2) NOT NULL,
    confirmed_at DATETIME NULL,
    dispute_note VARCHAR(300) NULL,
    transfer_marked_at DATETIME NULL,
    transfer_note VARCHAR(300) NULL,
    received_at DATETIME NULL,
    PRIMARY KEY (bill_id, user_id),
    CONSTRAINT fk_bill_share_bill FOREIGN KEY (bill_id) REFERENCES campus_group_bill(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS campus_group_bill_event (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    bill_id VARCHAR(36) NOT NULL,
    bill_version INT NOT NULL,
    actor_id INT NOT NULL,
    actor_name VARCHAR(80) NOT NULL,
    target_id INT NULL,
    action VARCHAR(40) NOT NULL,
    note VARCHAR(1000) NOT NULL DEFAULT '',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_bill_event_bill FOREIGN KEY (bill_id) REFERENCES campus_group_bill(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS campus_group_member (
    group_id VARCHAR(36) NOT NULL,
    user_id INT NOT NULL,
    joined_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (group_id, user_id),
    INDEX idx_group_member_user (user_id),
    CONSTRAINT fk_group_member_group FOREIGN KEY (group_id) REFERENCES campus_group_order(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS campus_group_report (
    id VARCHAR(36) PRIMARY KEY,
    group_id VARCHAR(36) NOT NULL,
    shop_name VARCHAR(80) NOT NULL,
    bill_id VARCHAR(36) NOT NULL,
    bill_version INT NOT NULL,
    reporter_id INT NOT NULL,
    reporter_name VARCHAR(80) NOT NULL,
    target_id INT NOT NULL,
    target_name VARCHAR(80) NOT NULL,
    amount DECIMAL(6,2) NOT NULL,
    reason VARCHAR(1000) NOT NULL,
    status VARCHAR(16) NOT NULL DEFAULT 'PENDING',
    resolution VARCHAR(1000) NULL,
    operator_id INT NULL,
    operator_name VARCHAR(80) NULL,
    version INT NOT NULL DEFAULT 1,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_report_status (status, updated_at),
    INDEX idx_report_group (group_id, target_id),
    CONSTRAINT fk_report_group FOREIGN KEY (group_id) REFERENCES campus_group_order(id),
    CONSTRAINT fk_report_bill FOREIGN KEY (bill_id) REFERENCES campus_group_bill(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS campus_group_report_event (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    report_id VARCHAR(36) NOT NULL,
    actor_id INT NOT NULL,
    actor_name VARCHAR(80) NOT NULL,
    actor_role VARCHAR(8) NOT NULL,
    action VARCHAR(24) NOT NULL,
    note VARCHAR(1000) NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_report_event FOREIGN KEY (report_id) REFERENCES campus_group_report(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
