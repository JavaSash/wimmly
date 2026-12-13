-- Old search cards carry the page and record number in their signed-in user's inline keyboard.
UPDATE chat_context
SET step_code = 'TRANSACTION_CARD',
    prev_step = COALESCE(prev_step, 'SEARCH_RESULTS')
WHERE step_code = 'SEARCH_RESULT_CARD';
