-- Reference only: the application creates this automatically.
CREATE DATABASE IF NOT EXISTS chargegrid;
USE chargegrid;

CREATE TABLE IF NOT EXISTS charging_history (
    bill_no       INT PRIMARY KEY,
    vehicle_no    VARCHAR(15) NOT NULL,
    owner_name    VARCHAR(40) NOT NULL,
    start_charge  INT NOT NULL,
    target_charge INT NOT NULL,
    priority      BOOLEAN NOT NULL,
    amount        DECIMAL(10,2) NOT NULL,
    slot_no       INT,
    status        VARCHAR(20) NOT NULL,
    created_at    TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);
