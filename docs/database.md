# База данных для MVP

Выбираем **PostgreSQL**. Она позволяет связать пользователей, группы и покупки и сохранить покупку со всеми взносами и долями за одну операцию. Если при сохранении произойдёт ошибка, вся операция отменится.

## Какие данные храним

**Пользователь** — это аккаунт в приложении. **Участник** — человек в конкретной группе. Один пользователь может состоять в нескольких группах. Владелец также может добавить человека по имени без регистрации. Тогда у участника будет свой `id`, а `user_id` останется пустым.

| Таблица | Что хранит | Основные поля |
| --- | --- | --- |
| `users` | Аккаунты | `id`, `name`, `phone`, `password_hash` |
| `groups` | Группы, их владельцев и версию данных | `id`, `name`, `owner_member_id`, `revision` |
| `members` | Участников каждой группы | `id`, `group_id`, `user_id`, `name` |
| `expenses` | Покупки, их стоимость, автора и способ деления | `id`, `group_id`, `created_by`, `title`, `amount_minor`, `split_mode`, `deleted_at` |
| `contributions` | Кто сколько заплатил за покупку | `expense_id`, `member_id`, `amount_minor` |
| `shares` | Какая часть стоимости приходится на каждого | `expense_id`, `member_id`, `amount_minor`, `weight` |
| `repayments` | Кто кому вернул деньги и кто подтвердил или отклонил возврат | `id`, `group_id`, `sender_member_id`, `recipient_member_id`, `amount_minor`, `status`, `created_by`, `decided_by` |
| `sessions` | Сессии пользователя, хеши токенов и сроки их действия | `id`, `user_id`, `access_hash`, `access_expires_at`, `refresh_hash`, `refresh_expires_at` |
| `invitations` | Приглашения в группу | `id`, `group_id`, `code_hash`, `expires_at` |

## Схема базы данных

На схеме показаны только ключевые поля. `PK` обозначает первичный ключ, `FK` — ссылку на другую таблицу. Например, `expenses` связана с `contributions` и `shares`, потому что у одной покупки может быть несколько взносов и долей.

```mermaid
erDiagram
    users {
        uuid id PK
    }
    sessions {
        uuid id PK
        uuid user_id FK
    }
    groups {
        uuid id PK
        uuid owner_member_id FK
    }
    invitations {
        uuid id PK
        uuid group_id FK
    }
    members {
        uuid id PK
        uuid group_id FK
        uuid user_id FK "может быть пустым"
    }
    expenses {
        uuid id PK
        uuid group_id FK
        uuid created_by FK
    }
    contributions {
        uuid expense_id PK, FK
        uuid member_id PK, FK
    }
    shares {
        uuid expense_id PK, FK
        uuid member_id PK, FK
    }
    repayments {
        uuid id PK
        uuid group_id FK
        uuid sender_member_id FK
        uuid recipient_member_id FK
        uuid created_by FK
        uuid decided_by FK "до решения пусто"
    }

    users ||--o{ sessions : "открывает"
    users |o--o{ members : "связан с"
    groups ||--|{ members : "включает"
    members ||--o| groups : "владеет"
    groups ||--o{ invitations : "имеет"
    groups ||--o{ expenses : "объединяет"
    users ||--o{ expenses : "создаёт"
    expenses ||--|{ contributions : "оплачена взносами"
    expenses ||--|{ shares : "делится на доли"
    members ||--o{ contributions : "вносит"
    members ||--o{ shares : "получает долю"
    groups ||--o{ repayments : "учитывает"
    members ||--o{ repayments : "отправитель"
    members ||--o{ repayments : "получатель"
    users ||--o{ repayments : "записывает"
    users |o--o{ repayments : "подтверждает или отклоняет"
```

## Как связаны таблицы

- При создании группы сервер добавляет создателя в `members`. Поле `groups.owner_member_id` указывает на эту запись. Один аккаунт может быть добавлен в группу только один раз.
- Каждая покупка и каждый возврат относятся к одной группе через `group_id`. В них можно указывать только участников этой группы. Авторы действий `created_by` и `decided_by` ссылаются на аккаунты в `users`.
- У покупки может быть несколько плательщиков и несколько потребителей. В каждом списке пара `expense_id` и `member_id` уникальна. Сумма взносов и сумма долей по отдельности должны равняться стоимости покупки.
- Все суммы храним в целых копейках. Удалённая покупка исключается из расчёта, а уже сделанные возвраты сохраняются.

## Как считается долг

По [API для MVP](../api/mvp/README.md) приложение получает снимок группы и само рассчитывает долги. Отдельная таблица долгов не нужна.

**Пример.** Аня заплатила за обед 1 000 ₽. Они с Борей поделили расход поровну. В базе будет одна покупка, один взнос Ани на 1 000 ₽ и две доли по 500 ₽. Боря должен Ане 500 ₽.

Боря перевёл Ане 200 ₽ и отметил это в приложении. В `repayments` появляется запись о возврате.

| Статус возврата | Долг Бори | Сколько ещё предложит перевести приложение |
| --- | ---: | ---: |
| `pending` — Аня ещё не ответила | 500 ₽ | 300 ₽ |
| `confirmed` — Аня подтвердила получение | 300 ₽ | 300 ₽ |
| `rejected` — Аня отклонила возврат | 500 ₽ | 500 ₽ |
