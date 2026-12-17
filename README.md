### Telegram budget bot Wimme

## Документация для разработки

- [Telegram-бот](tg-bot/README.md#разработка) принимает команды и ведёт диалог. В руководстве описано, как добавить команды, шаги, шаблоны, обработчики ввода и состояние диалога.
- [Бэкенд бюджета](budget/README.md#расширение-бэкенда) хранит данные и рассчитывает отчёты. В руководстве описано, как добавить REST-операции, JPA-сущности, миграции и категории транзакций.

## Release 0.1.0 (beta)
1. Work with user
   * registration
   * help command (how to)
   * info command (about, disclaimer, email for feedback) 
   * commands list
2. Work with transactions
   * add income
   * add expense
   * search
   * delete
3. Reports
   * balance
   * today report
   * this week report
   * this month report
   * this year report
4. Logic
   * Final step to clear dialogue temp data
   * Error step to send error messages to user
**130h**
**185 000 - 222 000 rub\release**

## Release 0.2.0

### Управление транзакциями
- Единый сценарий поиска, редактирования и удаления транзакций.
- Постраничный вывод результатов поиска.
- Комбинируемые фильтры по периоду, типу и категории транзакции.
- Редактирование существующих транзакций.
- Единая карточка транзакции с кнопками редактирования и удаления, доступная после создания и из результатов поиска.

### Создание транзакций
- Упрощённый сценарий создания с возможностью указания даты и комментария в произвольном порядке.
- Предварительный просмотр транзакции перед сохранением.
- Поддержка математических выражений при вводе суммы: `100+250*2`, `(100+200)/2`.

### UI/UX
- Главное пользовательское меню вместо slash-команд.
- Русскоязычный интерфейс и кнопки.
- Компактное расположение кнопок категорий — по три в ряд.
- Кнопки подтверждения «Да» и «Нет» в одном ряду.
- Форматирование денежных сумм с разделением разрядов пробелами в балансе и отчётах.
- Улучшенная навигация между экранами и сценариями.

### Технические улучшения
- Расширение REST API для редактирования, фильтрации и пагинации транзакций.
- Унификация сценариев и компонентов State Machine.
- Разделение отображаемых названий категорий и их внутренних англоязычных кодов.
- Защита от обработки неактуальных inline-кнопок.
- Отдельная конфигурация Telegram-бота для тестового окружения.
- Расширение покрытия автоматизированными тестами.

## Budget
250 000 - 300 000 rub developer salary
22 days * 8 hours = 176 work hours per month
1421-1705 rub\h

### Expenses
1. Release 0.1.0 = 130 hours, 185 000 - 222 000 rub
2. Server 03.2026-04.2026 - 464 rub
3. Server 04.2026-07.2026 - 1407 rub
4.

анализ конкурентов
1. https://www.reddit.com/r/ProductivityApps/comments/1mmb39m/i_made_a_budgeting_app_that_uses_ai_to_log/
2. https://www.reddit.com/r/androidapps/comments/1ik6l70/best_automated_budgeting_finance_manager_apps/
3. https://www.reddit.com/r/adhdwomen/comments/1hmf5a8/best_apps_for_budgeting_and_keeping_track_of/
4. https://www.reddit.com/r/Fire/comments/1eelps9/best_apps_for_spending_discipline_hitting_a_goal/
5. https://www.reddit.com/r/androidapps/comments/1mt8qqh/personal_finance_tracking_app_you_recommend/
6. https://www.reddit.com/r/AskGermany/comments/1fxnjgh/cool_finance_budgeting_apps/
7. https://www.reddit.com/r/AusFinance/comments/1s9g02t/budgeting_is_there_a_good_app_for_that/
8. tg tracken
9. @DekkeDenisVladimirovichBot
10. @BudgetBuddyValpriiiBot
11. @tracken_ai_bot
12. @Finnik1Bot
13. 

пример офферты после добавления платных подписок https://telegra.ph/Publichnaya-oferta-o-zaklyuchenii-dogovora-ob-okazanii-uslug-02-16?clckid=c53bff9f
