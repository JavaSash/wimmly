UPDATE chat_context SET step_code = 'MANAGE_TRANSACTIONS' WHERE step_code = 'SEARCH_TRANSACTIONS';
UPDATE chat_context SET flow_context = 'MANAGE_TRANSACTIONS' WHERE flow_context = 'SEARCH_TRANSACTIONS';
UPDATE chat_context SET error_step = 'MANAGE_TRANSACTIONS' WHERE error_step = 'SEARCH_TRANSACTIONS';