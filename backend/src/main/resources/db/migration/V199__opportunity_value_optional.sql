-- Valor do negócio pode ficar vazio ("Sem dados"), como no ClickMassa. O CHECK (value > 0) continua
-- valendo quando há valor; NULL passa no CHECK.
ALTER TABLE opportunities ALTER COLUMN value DROP NOT NULL;
