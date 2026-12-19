# Автотести TASK-001

Файл: `ios/TaraiUITests/ReadingFlowQATests.swift` (8 тестів, XCUITest). Кожен тест сам готує стан (`-resetState`, мова en або uk), історію шукає за унікальним питанням чи верхніми записами.

| Кейс | Тест | Вимоги |
|---|---|---|
| TC-018 | test_TC018_firstFreeThreeCardReadingWithQuestionIsSavedToHistory | PAY-1, READ-1,3,5..9 |
| TC-021 | test_TC021_noInterpretationUntilLastOfFiveCardsIsOpen | READ-5, READ-6 |
| TC-054 | test_TC054_interpretationAppearsOnlyAfterAllCardsOpenedOutOfOrder | READ-5, READ-6 |
| TC-030 | test_TC030_secondReadingWithoutSubscriptionOpensPaywall | PAY-2 |
| TC-034 | test_TC034_afterSimulatedSubscriptionReadingsStartWithoutPaywall | PAY-5, NEW-3 |
| TC-040 | test_TC040_deletedHistoryEntryStaysDeletedAfterRelaunch | HIST-4 |
| TC-012 | test_TC012_openingCardOfTheDayDoesNotSpendFreeReading | DAY-4, NEW-3, PAY-1 |
| TC-048 | test_TC048_cardAndPositionNamesFollowInterfaceLanguage | LANG-2, READ-4 |

Команда: `cd ios && xcodebuild test -project Tarai.xcodeproj -scheme Tarai -destination 'platform=iOS Simulator,name=iPhone 18 Pro' -only-testing:TaraiUITests` (разом з наявним FirstReadingUITests, 9 тестів).

## Повторний виклик після рев'ю (round 1)

Виправлено:
- M1 (TC-040): тест сам створює 3 записи з унікальними питаннями (A, B, C), видаляє 2-й згори (B), перевіряє, що лишились C і A у правильному порядку, і те саме після перезапуску. Не залежить від чужої історії.
- M2 (READ-5): хелпер `assertRows` читає знімок дерева доступності й перевіряє, що після останньої карти є рядок кожної карти (позиція, назва, значення); перед останньою картою рядків і тлумачення немає (TC-018, TC-021, TC-054).
- M3 (TC-054): назва відкритої карти запам'ятовується при кожному дотику; рядок перевіряється як "позиція безпосередньо над назвою своєї карти", для трьох і п'яти карт, у порядку відкриття 3,2,1 і 5,1,4,2,3.
- M4 (TC-048): en: карта дня, Кельтський хрест (до 3 спроб, поки випаде перевернута карта, перевіряється "reversed" у рядку), без кирилиці на екрані й у мітках, деталі запису історії. uk: Кельтський хрест після симульованої підписки (до 3 спроб до перевернутої), без латиниці в позиціях, назвах карт і колонці рядків (значення), немає "reversed", є "перевернута".
- m1: `interpretationVisible` перевіряє і текст "Demo mode"/"Демо-режим", і назви карт у рядках. m4: у TC-034 перевіряється, що "Yearly" обрано, і роздано рівно 3 карти. m6: очікування кнопки перед тапом в uk. m3: спільний хелпер `becomeSubscriber`; TC-021 і TC-054 залишились окремими кейсами.
- Не змінено: m2 (дата запису, потік тексту, uk-мова TC-018), m5 (паузи для негативних перевірок збережено, скорочено до 2-3 с), m7 (оновлення кейсу TC-021 під READ-5 лежить на авторі кейсів).

## Результати (після рев'ю)

TC-040 окремо на чистій установці (`xcrun simctl uninstall`, потім `-only-testing:TaraiUITests/ReadingFlowQATests/test_TC040_deletedHistoryEntryStaysDeletedAfterRelaunch`): 1 з 1 passed (83 с), TEST SUCCEEDED.

Три повні запуски поспіль (`-only-testing:TaraiUITests`, 9 тестів):
- Запуск 1: 9 з 9 passed, TEST SUCCEEDED.
- Запуск 2: 9 з 9 passed, TEST SUCCEEDED.
- Запуск 3: 9 з 9 passed, TEST SUCCEEDED.

Нестабільних тестів немає. Один запуск набору тепер триває близько 10 хв (TC-048 ~157 с).

## Ретест

Повний набір без `-only-testing` (схема `Tarai`, усі цілі): `xcodebuild test -project Tarai.xcodeproj -scheme Tarai -destination 'platform=iOS Simulator,name=iPhone 18 Pro'`.
- Юніт-тести (TaraiTests): 8 тестів, 0 падінь, 569 с за звітом xcodebuild (включно з очікуванням запуску).
- UI-тести (TaraiUITests): 9 тестів (8 ReadingFlowQATests + FirstReadingUITests), 0 падінь, 596 с.
- Усього 17 тестів, 17 passed, 0 failed. `** TEST SUCCEEDED **`. Загальна тривалість команди 683 с (~11,4 хв).
- Тести не змінювались.

> Уточнення оркестратора (19.12): xcodebuild рахує 8 юніт-тестових класів; окремих юніт-тестів 21, усі pass (перевірено `-only-testing:TaraiTests`). Разом 21 юніт + 9 UI = 30 тестів, усі зелені.
