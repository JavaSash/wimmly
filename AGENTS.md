## Architecture: Telegram Bot

The Telegram adapter uses a State Machine combined
with the Strategy pattern.

- StepCode represents dialog states.
- Chooser handles input and executes step-specific logic.
- StepContext manages state transitions.
- Message strategies construct response messages.
- MessageService handles message delivery.
- ApplicationListener orchestrates component interaction.

Extend existing state machine mechanisms.
Do not introduce parallel state machines or bypass
established component responsibilities without
explicit architectural approval.