CREATE DATABASE IF NOT EXISTS smart_cafe
  CHARACTER SET utf8mb4
  COLLATE utf8mb4_unicode_ci;

USE smart_cafe;

CREATE TABLE IF NOT EXISTS menu_items (
    id INT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(100) NOT NULL,
    category VARCHAR(50) NOT NULL,
    prep_seconds INT NOT NULL,
    price DECIMAL(10, 2) NOT NULL,
    is_active TINYINT(1) NOT NULL DEFAULT 1,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_menu_items_active (is_active)
);

CREATE TABLE IF NOT EXISTS orders (
    id INT AUTO_INCREMENT PRIMARY KEY,
    customer_name VARCHAR(100) NOT NULL,
    status ENUM('QUEUED', 'BREWING', 'READY', 'CANCELLED') NOT NULL DEFAULT 'QUEUED',
    notes VARCHAR(255) NOT NULL DEFAULT '',
    total_amount DECIMAL(10, 2) NOT NULL DEFAULT 0.00,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX idx_orders_status (status),
    INDEX idx_orders_created_at (created_at)
);

CREATE TABLE IF NOT EXISTS order_items (
    id INT AUTO_INCREMENT PRIMARY KEY,
    order_id INT NOT NULL,
    menu_item_id INT NOT NULL,
    quantity INT NOT NULL,
    unit_price DECIMAL(10, 2) NOT NULL,
    subtotal DECIMAL(10, 2) NOT NULL,
    INDEX idx_order_items_order_id (order_id),
    INDEX idx_order_items_menu_item_id (menu_item_id),
    CONSTRAINT fk_order_items_order
        FOREIGN KEY (order_id) REFERENCES orders(id)
        ON DELETE CASCADE,
    CONSTRAINT fk_order_items_menu
        FOREIGN KEY (menu_item_id) REFERENCES menu_items(id)
        ON DELETE RESTRICT
);

CREATE TABLE IF NOT EXISTS order_logs (
    id INT AUTO_INCREMENT PRIMARY KEY,
    order_id INT NOT NULL,
    status ENUM('QUEUED', 'BREWING', 'READY', 'CANCELLED') NOT NULL,
    message VARCHAR(255) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_order_logs_order_id (order_id),
    CONSTRAINT fk_order_logs_order
        FOREIGN KEY (order_id) REFERENCES orders(id)
        ON DELETE CASCADE
);

INSERT INTO menu_items (id, name, category, prep_seconds, price, is_active) VALUES
    (1, 'Espresso', 'Coffee', 5, 22000.00, 1),
    (2, 'Caffe Latte', 'Coffee', 8, 28000.00, 1),
    (3, 'Matcha Latte', 'Non-Coffee', 10, 32000.00, 1),
    (4, 'Iced Americano', 'Coffee', 4, 24000.00, 1),
    (5, 'Butter Croissant', 'Pastry', 6, 25000.00, 1),
    (6, 'Cold Brew', 'Coffee', 3, 27000.00, 1)
ON DUPLICATE KEY UPDATE
    name = VALUES(name),
    category = VALUES(category),
    prep_seconds = VALUES(prep_seconds),
    price = VALUES(price),
    is_active = VALUES(is_active);

INSERT IGNORE INTO orders (id, customer_name, status, notes, total_amount) VALUES
    (1, 'Table 02 - Raka', 'QUEUED', 'Less ice', 56000.00),
    (2, 'Table 05 - Nadia', 'READY', 'Extra hot', 22000.00),
    (3, 'Takeaway - Dimas', 'QUEUED', 'Oat milk', 32000.00);

INSERT IGNORE INTO order_items (id, order_id, menu_item_id, quantity, unit_price, subtotal) VALUES
    (1, 1, 2, 2, 28000.00, 56000.00),
    (2, 2, 1, 1, 22000.00, 22000.00),
    (3, 3, 3, 1, 32000.00, 32000.00);

INSERT IGNORE INTO order_logs (id, order_id, status, message) VALUES
    (1, 1, 'QUEUED', 'Order created and added to barista queue'),
    (2, 2, 'QUEUED', 'Order created and added to barista queue'),
    (3, 2, 'BREWING', 'Barista started preparing Espresso'),
    (4, 2, 'READY', 'Order ready for pickup'),
    (5, 3, 'QUEUED', 'Order created and added to barista queue');
