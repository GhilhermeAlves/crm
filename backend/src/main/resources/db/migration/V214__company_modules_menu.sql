-- V214__company_modules_menu.sql
-- Módulos alinhados ao menu. Nenhuma empresa perde tela: cada módulo novo liga onde o antigo
-- já estava ligado.

-- Vendas (Pipeline, Central de vendas e Pedidos) vira módulo próprio, separado do Comercial
-- (Leads e Histórico de interações).
UPDATE companies
   SET enabled_modules = enabled_modules || ',SALES'
 WHERE (',' || enabled_modules || ',') LIKE '%,CRM,%'
   AND (',' || enabled_modules || ',') NOT LIKE '%,SALES,%';

-- Canais (menu Conexões) sai do módulo de Conversas (menu Atendimento).
UPDATE companies
   SET enabled_modules = enabled_modules || ',CHANNELS'
 WHERE (',' || enabled_modules || ',') LIKE '%,INBOX,%'
   AND (',' || enabled_modules || ',') NOT LIKE '%,CHANNELS,%';

-- Simulador de crédito e Taxas do cartão viram uma tela só, que vem junto com o Financeiro
-- (um checkbox só na tela de Módulos).
UPDATE companies
   SET enabled_modules = enabled_modules || ',CREDIT_SIMULATOR'
 WHERE ((',' || enabled_modules || ',') LIKE '%,CARD_FEES,%'
        OR (',' || enabled_modules || ',') LIKE '%,FINANCE,%')
   AND (',' || enabled_modules || ',') NOT LIKE '%,CREDIT_SIMULATOR,%';

-- WhatsApp por QR e Telegram do Léo ficam dentro de Canais (um checkbox só).
UPDATE companies
   SET enabled_modules = enabled_modules || ',WHATSAPP'
 WHERE (',' || enabled_modules || ',') LIKE '%,CHANNELS,%'
   AND (',' || enabled_modules || ',') NOT LIKE '%,WHATSAPP,%';
UPDATE companies
   SET enabled_modules = enabled_modules || ',TELEGRAM'
 WHERE (',' || enabled_modules || ',') LIKE '%,CHANNELS,%'
   AND (',' || enabled_modules || ',') NOT LIKE '%,TELEGRAM,%';

-- E-mail e Taxas do cartão deixam de ser módulos. Os valores antigos continuam aceitos nas
-- empresas que os têm gravados, mas não entram mais no padrão.
ALTER TABLE companies
    ALTER COLUMN enabled_modules SET DEFAULT 'CRM,SALES,PATIENTS,AGENDA,FINANCE,TASKS,ASSISTANT,INBOX,CHANNELS,FOLLOW_UPS,CAMPAIGNS,WORKFLOWS,CATALOG,INVENTORY,REPORTS,STORAGE,AGENDA_SETTINGS,AI_AGENT,DOCUMENTS,DATA_MIGRATION,ROLES,AUDIT,CREDIT_SIMULATOR,PATIENT_BILLING,WHATSAPP,TELEGRAM,PEOPLE,SUPPLIERS,EMPLOYEES,LOCATIONS';
