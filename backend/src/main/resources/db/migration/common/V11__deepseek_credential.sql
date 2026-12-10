CREATE TABLE deepseek_credential (
    id SMALLINT PRIMARY KEY CHECK (id = 1),
    ciphertext VARBINARY(1100)
);
INSERT INTO deepseek_credential(id, ciphertext) VALUES (1, NULL);
UPDATE model_config SET credential_ref='db:deepseek_credential' WHERE credential_ref='env:DEEPSEEK_API_KEY';
