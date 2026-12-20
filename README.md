# Library Management System (Java 17)

An in-memory library system covering book, patron, lending and inventory management, plus all three optional
extensions: **multi-branch support with transfers, reservations with notifications, and recommendations**.
No external dependencies - only the JDK (logging uses `java.util.logging`).

## Run it

Requires JDK 17 or newer.

```bash
mkdir -p out
javac --release 17 -d out $(find src -name '*.java')

java -cp out com.library.app.Main              # interactive menu, preloaded with starter data
java -cp out com.library.app.Main --no-sample-data # interactive menu, starting empty
java -cp out com.library.app.Main --demo       # scripted walkthrough of every feature, no input needed
java -cp out com.library.app.Main --verbose    # add INFO logs on the console (combine with --demo if you like)
java -cp out com.library.LibraryTests          # 13 tests, exits non-zero on failure
```

### Using the interactive menu

The app is menu-driven: type the number of an option and press Enter (`0` goes back / exits).
Menus: **Books, Patrons, Lending, Inventory & branches, Reservations, Branch transfers, Recommendations**.

### Starter data (`SampleData`)

The app starts with hard-coded data so there is something to work with straight away: branches `MAIN` and
`EAST`; 8 books with copies; patrons `P-0001` Alice (student), `P-0002` Bob (faculty), `P-0003` Carol (regular);
some borrowing history; Alice has *Effective Java* on loan; and Bob has the only copy of *Dune*.

Try the reservation flow: `5` Reservations -> `1` reserve ISBN `9780441013593` as `P-0001` -> back ->
`3` Lending -> `2` return copy `BC-000005` at `MAIN`. Alice is notified that Dune is ready, and only she can check it out.

Starter data is optional and isolated in one class (`app/SampleData.java`) that nothing else depends on.
Start empty with `--no-sample-data`, or remove it permanently by deleting that class and the one
`SampleData.load(lib)` line in `Main`. (`--demo` builds its own data and ignores it.)

Invalid input (wrong menu number, non-numeric year, unknown patron, rule violations) prints a message
starting with `!` and returns to the menu; it never crashes the app. The UI (`ConsoleApp`) only does input and
output - all rules live in the services.

Logs are always written to `logs/library.log`. A minimal `pom.xml` is included (`mvn compile`), but the
commands above are the tested path.

## Features -> where they live

| Requirement | Implementation |
|---|---|
| Book model, add / remove / update | `Book` (record), `BookService` |
| Search by title, author, ISBN | `SearchStrategy` + `Title/Author/IsbnSearchStrategy`, `BookService.search*` |
| Patrons: add, update, borrowing history | `Patron` (+ 3 subclasses), `PatronService`, `LoanRecord` |
| Checkout and return | `LendingService` |
| Available vs borrowed tracking | `BookItem` (per-copy status), `InventoryService.summary(...)` |
| Multi-branch, transfers | `Branch`, `InventoryService`, `TransferService` |
| Reservations + notifications | `ReservationService`, `ReservationNotificationListener`, `NotificationChannel` |
| Recommendations | `recommendation` package |
| Logging | `java.util.logging` in every service, `AuditLogListener`, `LoggingConfig` |

## Class diagram

```mermaid
classDiagram
    direction LR

    class Book {
        <<record>>
        isbn
        title
        author
        publicationYear
        genre
    }
    class BookItem {
        barcode
        isbn
        branchId
        status
        markBorrowed()
        markReturned()
        placeHold()
        startTransfer()
    }
    class Branch {
        <<record>>
        id
        name
    }
    class Patron {
        <<abstract>>
        id
        name
        email
        preferredGenres
        maxActiveLoans()*
        loanPeriodDays()*
    }
    class RegularPatron
    class StudentPatron
    class FacultyPatron
    class PatronFactory {
        create(type, ...)$
    }
    class LoanRecord {
        loanId
        checkoutDate
        dueDate
        returnDate
    }
    class Reservation {
        status
        readyBarcode
    }

    Patron <|-- RegularPatron
    Patron <|-- StudentPatron
    Patron <|-- FacultyPatron
    PatronFactory ..> Patron : creates
    Patron "1" o-- "*" LoanRecord : history
    BookItem "*" --> "1" Book : copy of
    BookItem "*" --> "1" Branch : located at
    Reservation "*" --> "1" Patron
    Reservation "*" --> "1" Book

    class BookRepository {
        <<interface>>
    }
    class PatronRepository {
        <<interface>>
    }
    class InMemoryBookRepository
    class InMemoryPatronRepository
    BookRepository <|.. InMemoryBookRepository
    PatronRepository <|.. InMemoryPatronRepository

    class BookService
    class PatronService
    class InventoryService
    class LendingService
    class ReservationService
    class TransferService
    class RecommendationService

    BookService --> BookRepository
    BookService --> InventoryService
    BookService ..> SearchStrategy
    PatronService --> PatronRepository
    InventoryService --> BookRepository
    InventoryService "1" o-- "*" BookItem
    InventoryService "1" o-- "*" Branch
    LendingService --> InventoryService
    LendingService --> PatronRepository
    ReservationService --> InventoryService
    ReservationService --> PatronRepository
    TransferService --> InventoryService
    RecommendationService --> RecommendationStrategy

    class SearchStrategy {
        <<interface>>
        matches(book, query)
    }
    class TitleSearchStrategy
    class AuthorSearchStrategy
    class IsbnSearchStrategy
    SearchStrategy <|.. TitleSearchStrategy
    SearchStrategy <|.. AuthorSearchStrategy
    SearchStrategy <|.. IsbnSearchStrategy

    class RecommendationStrategy {
        <<interface>>
        score(patron)
    }
    class GenreAffinityStrategy
    class CollaborativeFilteringStrategy
    class WeightedHybridStrategy
    RecommendationStrategy <|.. GenreAffinityStrategy
    RecommendationStrategy <|.. CollaborativeFilteringStrategy
    RecommendationStrategy <|.. WeightedHybridStrategy
    WeightedHybridStrategy o-- RecommendationStrategy

    class EventPublisher {
        subscribe()
        publish()
    }
    class LibraryEventListener {
        <<interface>>
        onEvent(event)
    }
    class AuditLogListener
    class ReservationNotificationListener
    class NotificationChannel {
        <<interface>>
        send(patron, message)
    }
    class ConsoleNotificationChannel
    LibraryEventListener <|.. AuditLogListener
    LibraryEventListener <|.. ReservationNotificationListener
    LibraryEventListener <|.. ReservationService
    NotificationChannel <|.. ConsoleNotificationChannel
    ReservationNotificationListener --> NotificationChannel
    EventPublisher o-- LibraryEventListener
    LendingService ..> EventPublisher : publishes
    TransferService ..> EventPublisher : publishes
    InventoryService ..> EventPublisher : publishes
    ReservationService ..> EventPublisher : publishes

    class LibrarySystem {
        <<composition root>>
    }
    LibrarySystem ..> BookService
    LibrarySystem ..> LendingService
```

Packages: `model`, `repository`, `service`, `search`, `event`, `notification`, `recommendation`, `exception`, `app`.

## Design patterns

1. **Strategy** - `SearchStrategy` (title / author / ISBN) and `RecommendationStrategy` (genre affinity,
   collaborative filtering, weighted hybrid). New search or ranking logic is a new class; no existing code changes.
2. **Observer** - `EventPublisher` notifies `LibraryEventListener`s. Services publish facts (`BookReturned`,
   `TransferCompleted`, ...) without knowing who cares. Three observers: the audit logger, the reservation
   queue, and the patron notifier. This is what makes "tell the patron when the book is back" work without
   `LendingService` knowing anything about reservations.
3. **Factory** - `PatronFactory` creates the right `Patron` subclass from a `PatronType`.
4. **Repository** - `BookRepository` / `PatronRepository` hide storage; only in-memory versions exist.
5. **Composite** (light) - `WeightedHybridStrategy` is itself a strategy made of strategies.

## OOP and SOLID in this code

- **Encapsulation** - `BookItem` guards its own state machine (`AVAILABLE -> BORROWED / ON_HOLD / IN_TRANSIT`),
  so an illegal transition such as lending a copy in transit throws instead of corrupting data. `Book` is an
  immutable record; `Patron` exposes its history only as an unmodifiable list.
- **Inheritance and polymorphism** - `RegularPatron`, `StudentPatron` and `FacultyPatron` override
  `maxActiveLoans()` and `loanPeriodDays()`; `LendingService` just calls them, with no `if (type == ...)`.
- **Abstraction** - repositories, strategies, listeners and `NotificationChannel` are interfaces.
- **S** - one reason to change per class: `BookService` (catalogue), `InventoryService` (copies and branches),
  `LendingService` (loans), `ReservationService` (queues), `TransferService` (moves).
- **O** - add a search criterion, recommender, notification channel or event listener by adding a class.
- **L** - every `Patron` subclass and every strategy is usable wherever its base type is expected.
- **I** - small interfaces (`SearchStrategy` has one method, `NotificationChannel` has one).
- **D** - services depend on repository and strategy interfaces. `LibrarySystem` is the only place that
  picks concrete classes, and tests inject a `Clock` and a lambda `NotificationChannel`.

## Key behaviours and rules

- A title (`Book`) is separate from its physical copies (`BookItem`), so a library can own several copies in
  several branches. Checkout picks a copy at the requested branch; a book may be returned to any branch.
- **Lending limits** come from the patron type: Regular 3 loans / 14 days, Student 5 / 21, Faculty 10 / 30.
  A patron cannot hold two copies of the same title.
- **Removal rules**: a book can be removed only when every copy is on the shelf; a patron only when they have
  no active loans.
- **Reservations** are allowed only when no copy is on a shelf. They form a FIFO queue per title. When a copy
  becomes available (return, transfer arrival or new copy), it is put **on hold** for the first patron, who is
  notified. Other patrons cannot check it out. Cancelling a ready reservation passes the copy to the next in line.
- **Transfers** are two steps: `initiate` (copy is `IN_TRANSIT`, unavailable) and `complete` (copy is
  `AVAILABLE` at the destination). Only shelf copies can be transferred.
- **Recommendations**: `GenreAffinityStrategy` builds genre and author frequency maps from the patron's history
  (plus a bonus for declared preferred genres). `CollaborativeFilteringStrategy` uses an inverted index
  (`isbn -> readers`) so it only visits patrons who share a book with the target, and weighs them by Jaccard
  similarity. The hybrid normalises and blends both (40% / 60%). `RecommendationService` removes books already
  read and keeps the top *k* with a bounded min-heap, O(n log k).
- **Collections used**: `Map` / `LinkedHashMap` / `HashMap` (repositories, copies, indexes), `EnumMap` and
  `EnumSet` (genres), `Set` (read-sets), `List` (history), `Deque` (reservation queues), `PriorityQueue`
  (top-k).
- **Errors** are domain exceptions (`NotFoundException`, `DuplicateEntityException`,
  `OperationNotAllowedException`); invalid input throws `IllegalArgumentException`.
- **Logging**: each service logs important actions, and `AuditLogListener` logs every event. A failing event
  listener is logged at `SEVERE` and does not abort the operation that triggered it.

## Assumptions and limitations

- Data lives in memory only (as the brief allows); the app is single-threaded, so services are not synchronised.
- No fines, hold expiry or loan renewal; overdue loans are detected (`LendingService.overdueLoans()`) but not penalised.
- ISBNs are checked for shape (10 or 13 digits), not for the check digit.
- An in-transit copy is counted under its origin branch in `InventoryService.summary(branchId)`.
- Logging uses the JDK's `java.util.logging` to keep the project dependency-free; since services only call
  `Logger`, switching to SLF4J/Logback is a mechanical change.

## Project layout

```
src/main/java/com/library/
  app/             Main, ConsoleApp (interactive menu), SampleData (starter data), LibrarySystem (wiring), LoggingConfig
  model/           Book, BookItem, Patron (+3 types), PatronFactory, LoanRecord, Reservation, Branch
  repository/      BookRepository, PatronRepository + in-memory versions
  service/         Book, Patron, Inventory, Lending, Reservation, Transfer services
  search/          SearchStrategy + 3 implementations
  event/           LibraryEvent, EventPublisher, LibraryEventListener, AuditLogListener
  notification/    NotificationChannel, ConsoleNotificationChannel, ReservationNotificationListener
  recommendation/  strategies + RecommendationService
  exception/       domain exceptions
src/test/java/com/library/LibraryTests.java
```
