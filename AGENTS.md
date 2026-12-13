# Project instructions

Read and follow [the shared agent instructions](D:/IdeaProjects/ai-models/agents/common.md) before starting any task. Resolve shared agent resources relative to the `ai-models` repository root.

## Mandatory architecture rules

- Follow the existing architecture for every change. Extend the mechanisms already used by the affected module.
- Keep each responsibility with its designated component. Apply the same boundaries to work delegated through services, helpers, or events.
- If a change requires an architectural exception, explain which boundary it affects and obtain explicit architectural approval before implementing it.
- Treat existing deviations as exceptions. Do not copy them into new or modified flows.

## Telegram bot

The Telegram adapter combines a state machine with the Strategy pattern. Extend the existing state machine for all conversation flows. Do not introduce a parallel state machine or a separate routing path.

### Input and transitions

| Component | Required responsibility |
| --- | --- |
| `StepCode` | Identify the conversation state and define the response type and whether the bot waits for input (`botPause`). |
| `TelegramConsumer`, `ReceiverService` | Receive Telegram updates, recognize commands, and forward other input with the current step context. |
| `Command` | Prepare flow data and initiate the first step. |
| `ApplicationListener` | Check that callbacks are current, coordinate input handling, request the next step, persist the transition, and initiate response delivery. Leave routing decisions to `Step` strategies. |
| `LogicContext` | Resolve the handler by step and input type. For buttons that start a flow, resolve the handler by callback prefix. |
| `MessageChooser`, `CallbackChooser` | Validate input, run the current step's logic, call a domain service when needed, save the result, and return an execution status to the caller. |
| `StepContext` | Resolve the applicable `Step` strategy and ask it for the next step. |
| `Step` | Select the next `StepCode` based on the processing result, conversation state, or action. An automatic step may call a domain service directly without a chooser. |
| `ErrorService` | Store the error and the return step so the `Step` strategy can route to `ERROR` and resume the conversation after the error message. |

### Chooser boundaries

A chooser must never perform any of these actions, directly or through a delegate.

- Depend on `ApplicationEventPublisher` or publish events that control the conversation.
- Call `ApplicationListener` or `StepContext`.
- Select or persist the next step.
- Initiate message delivery.

Some existing search and edit choosers publish conversation events. When extending those flows, follow the `ASK_COMMENT` example below.

### Data and responses

| Component | Required responsibility |
| --- | --- |
| Domain services | Perform business operations such as saving a financial transaction. Apply related local changes atomically. Keep network calls outside database transactions. |
| Repositories in `repository/` | Read and write conversation context, drafts, and filters. For guarded transitions, check the expected state as part of the write. |
| Data providers in `strategy/data/` | Prepare the response model for the step. For paginated results, load the requested page. |
| `MessageContext` | Select the `Message` strategy by `StepCode` and assemble the response using a provider or a supplied model. |
| `Message` | Build the text, buttons, and optional file. Leave delivery to `MessageService`. |
| `MessageService` | Send the response through Telegram and handle the sent message ID. When `botPause = false`, request continuation through `StepContext`. |

### Conversation state management

- Use existing database-backed conversation contexts and transaction drafts to transfer state between State Machine components.
- Chooser prepares and persists functional data.
  Step reads the persisted state to determine the route.
  Data providers read it to prepare the response model.
- Extend existing context tables and repositories when additional state is required.
- Do not introduce alternative state-transfer mechanisms or parallel transition contexts without architectural approval.
- Reuse existing context cleanup and error recovery mechanisms.
- Do not introduce guaranteed recovery of unfinished dialogs unless explicitly required.

### Reference flow for `ASK_COMMENT`

1. `ApplicationListener` verifies that the callback is current and dispatches it through `LogicContext` to [AskCommentChooser](tg-bot/src/main/kotlin/ru/telegram/bot/adapter/strategy/logic/transaction/AskCommentChooser.kt).
2. The chooser stores the yes or no answer as `true` or `false` in `accept` and returns `ExecuteStatus.FINAL`. For an unknown answer, it returns `ExecuteStatus.NOTHING` without changing any data.
3. On `FINAL`, the listener calls `StepContext.next`. [AskCommentStep](tg-bot/src/main/kotlin/ru/telegram/bot/adapter/strategy/stepper/transaction/AskCommentStep.kt) reads `accept` and returns `ENTER_COMMENT` for `true`, `CREATE_TRANSACTION` for `false`, or `null` if the answer is missing.
4. When the strategy returns a next step, the listener applies the transition and calls `MessageService`.
