## Ćwiczenie 1

Zapis pacjentki do wizyty znikał ponieważ metoda book() była wywolywana wewnątrz metody bookIfFree() co powodowało pominiecię Spring proxy(Self-invocation czyli wywoałnie metody wewnątrz innej metody) więc adnotacja @Transactional nad metodą book() sie nie uruchamiała.

Java prawidlowo wykonała wszystkie metody i stan obiektów zgadzał się w pamięci aplikacji ale Hibernate nie śledził pobranego obiektu więc nie mial jak wykryć wprowadzonej zmiany. Przeniesienie @Transactional nad metode bookIfFree() która jest wywoływana przez Spring Proxy  otwierało transakcje w prawidłowym momencie dzięki czemu hibernate wykrywał zmiane przez dirty-checking i zapisywał ją do bazy danych.

### Przebieg wywołania przed naprawą

```text
VisitController (POST)
    ↓
Spring Proxy (nie otwiera transakcji)
    ↓
VisitService.bookIfFree()
    ↓
getVisit(id) → isFree()
    ↓
this.book() — pominięcie proxy (self-invocation)
    ↓
getVisit(id)
    ↓
visit.book(patientName)
    ↓
return visit
    ↓
Zmiana tylko w pamięci aplikacji, brak UPDATE w bazie
```

### Przebieg wywołania po naprawie

```text
VisitController (POST)
    ↓
Spring Proxy (otwarcie transakcji)
    ↓
VisitService.bookIfFree() @Transactional
    ↓
getVisit(id) → isFree()
    ↓
this.book() — nadal pomija proxy, ale transakcja już trwa
    ↓
getVisit(id)
    ↓
visit.book(patientName)
    ↓
return visit
    ↓
Dirty checking → UPDATE → COMMIT
    ↓
Zmiana zapisana w bazie danych
```