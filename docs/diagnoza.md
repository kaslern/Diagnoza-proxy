## Ćwiczenie 1

Zapis pacjentki do wizyty znikał ponieważ metoda book() była wywolywana wewnątrz metody bookIfFree() co powodowało pominiecię Spring proxy(Self-invocation czyli wywoałnie metody wewnątrz innej metody) więc adnotacja @Transactional nad metodą book() sie nie uruchamiała.

Java prawidlowo wykonała wszystkie metody i stan obiektów zgadzał się w pamięci aplikacji ale Hibernate nie śledził pobranego obiektu więc nie mial jak wykryć wprowadzonej zmiany. Przeniesienie @Transactional nad metode bookIfFree() która jest wywoływana przez Spring Proxy  otwierało transakcje w prawidłowym momencie dzięki czemu hibernate wykrywał zmiane przez dirty-checking i zapisywał ją do bazy danych.

### Przebieg wywołania przed naprawą

```text
VisitController (POST)
    ↓
Spring Proxy (nie otwiera transakcji serwisu)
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

### Weryfikacja

- [ ] Przed naprawą POST zwraca pacjentkę, ale GET /visits pokazuje wolny termin.
- [ ] Przed naprawą w logach nie występuje UPDATE.
- [ ] Po naprawie pacjentka jest widoczna na liście wizyt.
- [ ] Ponowna próba rezerwacji zajętego terminu zwraca 409 Conflict.
- [ ] W logach po naprawie występuje UPDATE.

---

## Ćwiczenie 2

W tym ćwiczeniu podobnie jak w ćwiczeniu 1 problemem jest źle postawiona adnotacja @Transactional która jest postawiona nad metodą którą wywołuje inna metoda wewnątrz tego samego obiektu(self-invocation). Dodatkowo metoda była private więc spring proxy nie może nadpisać takiej metody.

### Naprawa

Przeniesienie @Transactional nad metodę reschedule() powoduje otwarcie transakcji przed pobraniem encji z bazy danych. Metoda applyReschedule() nadal jest private i omija proxy ale wykonuje się już wewnątrz aktywnej transakcji dzięki czemu Hibernate wykrywa zmianę godziny wizyty i zapisuje ją do bazy danych.

### Przebieg wywołania przed naprawą

```text
VisitController (POST)
    ↓
Spring Proxy (nie otwiera transakcji serwisu)
    ↓
VisitService.reschedule()
    ↓
getVisit(id)
    ↓
Koniec transakcji repozytorium (encja detached)
    ↓
applyReschedule() — self-invocation + private
    ↓
visit.moveTo(startsAt)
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
VisitService.reschedule() @Transactional
    ↓
getVisit(id) — encja managed
    ↓
applyReschedule() — wykonanie w aktywnej transakcji
    ↓
visit.moveTo(startsAt)
    ↓
return visit
    ↓
Dirty checking → UPDATE → COMMIT
    ↓
Zmiana zapisana w bazie danych
```

### Ostrzeżenia przy starcie aplikacji

Spring nie ostrzegał o problemie w metodzie applyReschedule()]

### Weryfikacja

- [ ] Przed naprawą POST zwraca godzinę 11:00, ale GET /visits nadal pokazuje 10:00.
- [ ] Po naprawie GET /visits pokazuje godzinę 11:00.
- [ ] W logach po naprawie występuje UPDATE.

---

## Ćwiczenie 3

### Przewidywanie

Spodziewam się NullPointerException na polu visitRepository ponieważ metoda findById() jest final więc Spring Proxy nie może jej nadpisać i przekazać wywołania do właściwego obiektu serwisu.

### Przyczyna

Spring Proxy wykonuje odziedziczoną metodę findById() na samym sobie zamiast przekazać jej wykonanie do właściwego obiektu VisitService. Pole visitRepository w obiekcie proxy ma wartość null ponieważ repozytorium zostało wstrzyknięte do właściwego obiektu serwisu a nie do proxy. Powoduje to NullPointerException i błąd HTTP 500.

### Logi

Ostrzeżenie przy starcie aplikacji:

```text
Public final method [public final com.github.kurs.diagnosis.Visit com.github.kurs.diagnosis.VisitService.findById(java.lang.Long)] cannot get proxied via CGLIB, consider removing the final marker or using interface-based JDK proxies.
```

Wyjątek podczas wykonania requestu:

```text
java.lang.NullPointerException: Cannot invoke "com.github.kurs.diagnosis.VisitRepository.findById(Object)" because "this.visitRepository" is null
```

### Naprawa

Usunięcie final z metody findById() pozwala Spring Proxy nadpisać metodę, obsłużyć transakcję i przekazać jej wykonanie do właściwego obiektu serwisu który posiada wstrzyknięte repozytorium.

### Przebieg wywołania przed naprawą

```text
VisitController (GET)
    ↓
Spring Proxy
    ↓
Proxy nie może nadpisać metody final
    ↓
Wykonanie findById() na obiekcie proxy
    ↓
getVisit(id)
    ↓
visitRepository = null
    ↓
NullPointerException
    ↓
HTTP 500
```

### Przebieg wywołania po naprawie

```text
VisitController (GET)
    ↓
Spring Proxy (przechwycenie wywołania)
    ↓
Otwarcie transakcji readOnly
    ↓
Właściwy obiekt VisitService.findById()
    ↓
getVisit(id)
    ↓
Prawidłowo wstrzyknięte visitRepository
    ↓
Pobranie wizyty z bazy danych
    ↓
Zakończenie transakcji
    ↓
HTTP 200 OK
```

### Weryfikacja

- [ ] Przewidywanie zgadza się z wyjątkiem w logach lub opisano różnice.
- [ ] GET /visits/1 zwraca 200 OK i dane wizyty.
- [ ] Ostrzeżenie przy starcie aplikacji już nie występuje.