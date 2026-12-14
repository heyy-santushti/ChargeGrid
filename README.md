# ChargeGrid - Console Based EV Charging Slot Manager (Java)

Vehicle owner details lo -> simulated BMS se battery verify karo -> bill generate karo -> **pehle bill pay** -> phir
Slot 1-4 mein charging, ya slot full ho to **WAITING** state. Charging complete hote hi
slot free hota hai, waiting wala vehicle wo slot **acquire** kar leta hai aur
finished vehicle **COMPLETED** list mein chala jata hai.

## Run kaise karein

Java 8+ chahiye (JDK).

    Linux / Mac :  ./run.sh
    Windows     :  run.bat

Manual:

    javac -d out src/chargegrid/*.java
    java -cp "out:lib/*" chargegrid.ChargeGridApp        (Windows: "out;lib/*")

## VS Code mein kaise chalayein

1. `File > Open Folder` se **ChargeGrid folder ko hi open karo** (uska parent folder nahi).
   Warna "declared package does not match expected package" error aata hai.
2. Extension "Extension Pack for Java" install hona chahiye.
3. Agar error phir bhi dikhe: `Ctrl+Shift+P` > "Java: Clean Java Language Server Workspace" > Restart.
4. `ChargeGridApp.java` kholo aur Run dabao (ya F5). Input terminal mein hi type karna.
5. Sabse safe tareeka: VS Code ke Terminal mein (folder = ChargeGrid) ye chalao:
   Windows PowerShell:  `.\run.bat`
   Kisi **single file** (jaise Bill.java) par Run mat dabana - wo akeli file compile karta hai aur
   "cannot find symbol" error aata hai. Hamesha `ChargeGridApp.java` ya `run.bat` se chalao.

## Database (JDBC) - optional

Billing history MySQL mein save hoti hai. Bina MySQL ke bhi menu 7 poora kaam karta hai:
history tab memory mein rehti hai (program band hone par chali jati hai).

1. MySQL install karo, `src/chargegrid/DBConfig.java` mein USER / PASSWORD change karo.
2. `mysql-connector-j-8.x.jar` download karke `lib/` folder mein daalo.
3. Database + table khud ban jaate hain (`schema.sql` sirf reference ke liye hai).

## Menu

    1. Register vehicle & generate bill      6. Reports (sorting, revenue, activity)
    2. Pay bill (slot / waiting)             7. Billing history (JDBC CRUD)
    3. View slots & waiting queue            8. Slot thread monitor
    4. View completed vehicles               0. Exit
    5. Check vehicle status

## Automatic battery verification (Simulated BMS)

During registration, the customer enters a declared battery percentage. ChargeGrid then
asks the `BatterySensor` abstraction for a reading from `SimulatedBMS`. The detected
reading becomes the vehicle's verified initial charge and is the ONLY value used by
`Bill` for calculating the energy charge. If the customer's declared value differs,
the application displays a mismatch warning and prints both values on the receipt.

Repeatable demo vehicle numbers:

| Vehicle number | Simulated BMS reading |
|---|---:|
| CH01AB1234 | 25% |
| PB10CD5678 | 65% |
| DL8CAF0001 | 40% |
| HR26EF2345 | 55% |
| RJ14GH6789 | 18% |
| UP16JK4321 | 72% |
| KA03LM9876 | 33% |
| MH02NP2468 | 47% |
| GJ01QR1357 | 61% |
| TN09ST8642 | 29% |
| PB11UV1122 | 84% |
| CH03WX5566 | 12% |
| DL01YZ7788 | 93% |

A charging session must increase the verified BMS reading by at least **5 percentage points**.
For example, if BMS detects 25%, targets 26%-29% are rejected; 30% or higher is accepted.
If the detected level is above 95%, a new session is cancelled because a 5-point increase
cannot be achieved without exceeding 100%.

Other valid vehicle numbers receive a stable simulated reading (15%-75%) based on the
registration number. The same number always produces the same reading. This is a
software simulation for evaluation; it does NOT communicate with a real vehicle BMS,
OBD-II port, or physical sensor.

## Billing rule

    Energy   = (target% - current%) x Rs 5
    Priority = Energy x 50% extra + Rs 30 flat      (sirf priority wale ko)
    GST      = 18% of (Energy + Priority)
    Total    = Energy + Priority + GST

Priority vehicle waiting queue mein bhi pehle serve hota hai (PriorityQueue + Comparable).

## Syllabus mapping (kahan kya use hua)

| Syllabus topic | File / jagah |
|---|---|
| Classes, objects, constructors, this/static | `Vehicle`, `Bill` (static `counter`), `ChargingSlot`, `SimulatedBMS` |
| Abstraction / interface implementation | `BatterySensor` interface -> `SimulatedBMS` |
| Checked exceptions | `SensorException` from battery sensor read operation |
| Inheritance | `ChargeGridException` -> `InvalidInputException`, `PaymentException`, ... |
| Polymorphism / abstraction / interfaces | `Billable` interface -> `Bill`; `Comparable`, `Comparator`, `Runnable` implementations |
| Strings, immutability, comparison, search, manipulation | `Validator` (trim, toUpperCase, replace, charAt, substring, split, equalsIgnoreCase) |
| StringBuilder / formatting | `Bill.generateReceipt()`, `Display`, `String.format` |
| Wrapper classes | `Integer.valueOf/parseInt`, `Double.parseDouble`, `Double` in TreeMap (autoboxing), `Character.isLetter...` |
| Checked / unchecked exceptions, try-catch-finally, multi-catch | `ChargeGridApp` (multi-catch, finally), `NumberFormatException`, `IllegalStateException` |
| throw / throws / custom exceptions / propagation | `ChargingStation.payBill()` -> `ChargeGridApp.payBill()` |
| ArrayList, LinkedList, HashSet, HashMap, LinkedHashMap, TreeMap | `ChargingStation` fields (see class comment) |
| Queue / Deque / PriorityQueue | `waitingQueue` (PriorityQueue), `eventLog` (Deque) |
| Iterator / ListIterator | `displaySlots`, `displayCompleted` (ListIterator backwards) |
| Comparable / Comparator / Collections utility | `Vehicle.compareTo`, 3 comparator classes, `Collections.sort/reverse/max` |
| Thread, Runnable, start/run, sleep, join, interrupt | `ChargingSlot` |
| Thread life cycle, daemon threads, priorities | `ChargingSlot` constructor + menu option 8 |
| synchronized methods/blocks, race conditions, intrinsic locks | `ChargingStation`, `Vehicle` |
| wait() / notifyAll(), guarded blocks, producer-consumer | `ChargingSlot.run()` (consumer) + `assign()` (producer) |
| JDBC architecture, driver, URL, DriverManager, Connection | `DBConfig`, `BillingRepository.connect()` |
| Statement / PreparedStatement, executeQuery / executeUpdate, parameter binding | `BillingRepository` |
| CRUD, ResultSet cursor iteration, typed getters, object mapping | `BillingRepository`, `HistoryRecord` |
| Resource management | try-with-resources on Connection / Statement / ResultSet |

## Thread design (short)

* 4 slots = 4 daemon threads. A free slot thread sits in `wait()`.
* Payment (main thread) calls `assign()` -> `notifyAll()` -> slot thread wakes and charges
  1% every 150 ms (`ChargingStation.MILLIS_PER_PERCENT`, change to speed up / slow down).
* On finish the slot thread calls `completeCharging()` (synchronized): vehicle -> COMPLETED,
  slot freed, next waiting vehicle is polled from the PriorityQueue and assigned.
* Lock order is always station -> slot -> vehicle, so there is no deadlock.
