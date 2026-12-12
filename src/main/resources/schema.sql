CREATE TABLE IF NOT EXISTS designs (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    student VARCHAR(80) NOT NULL,
    advisor VARCHAR(80) NOT NULL,
    title VARCHAR(150) NOT NULL,
    description VARCHAR(2000) NOT NULL,
    stage INT NOT NULL DEFAULT 0,
    review VARCHAR(2000),
    proposal VARCHAR(6000),
    midterm VARCHAR(6000),
    midterm_passed BOOLEAN,
    final_defense VARCHAR(6000),
    final_passed BOOLEAN,
    materials VARCHAR(6000),
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
