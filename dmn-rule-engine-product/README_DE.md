# Axon Ivy Rules Engine

Nutzen Sie Geschäftsregeln in Ihren Prozessen, ohne Code zu schreiben. Regeln sind
[DMN](https://www.omg.org/dmn/)-Entscheidungstabellen und liegen als `.dmn`-Dateien in Ihrem Ivy-Projekt. Die
DMN-Engine von Apache KIE (Kogito und Drools) wertet sie innerhalb der Axon Ivy Engine aus. Sie müssen also nichts
weiter installieren oder betreiben.

- **Business Rule Task**: ein Prozesselement, das eine Entscheidung mit Ihren Prozessdaten auswertet.
- **New DMN Rule**: erzeugt eine Entscheidungstabelle aus Ihren Datenklassen. Sie tragen nur noch die Regeln ein.
- **Regeln ohne Deployment ändern**: Regeln im Axon Ivy Portal oder in einem Editor-Dialog im Browser bearbeiten,
  versionieren, aktivieren (sofort oder zu einem Datum) und zurücksetzen.

## Demo

Starten Sie `InvoicePricingDemo/start.ivp`, um eine Rechnung mit sechs Positionen zu sehen. Die Rabatte berechnet
`dmn/invoice-discount.dmn`. Ändern Sie die Rechnung und klicken Sie auf **Apply rules**: Die Seite zeigt die Rabatte,
die Summe und die Regel, die gegriffen hat.

Probieren Sie diese Szenarien aus:

1. **Kundenstufe:** Ändern Sie Silver in Gold. Der Rabatt steigt von 2 % auf 5 %, dazu kommt 1 % Sonderrabatt für die
   3 Zubehörpositionen.
2. **Kategorien:** Ändern Sie die Kategorie einer Position und beobachten Sie, wie sich der Sonderrabatt ändert.
3. **Bestellwert:** Erhöhen Sie die Anzahl Laptops von 4 auf 5. Die Summe erreicht 10.400, deshalb entscheidet die
   Regel für Bestellungen ab 10.000.
4. **Regel live ändern:** Ändern Sie im Portal unter **Rule Management** den Rabatt von „Silver customer“ von 2 % auf
   3 % und klicken Sie auf **Save and activate**. Klicken Sie erneut auf **Apply rules**: Die Änderung wirkt ohne
   erneutes Deployment. Mit **Rollback** machen Sie sie rückgängig.

So ist die Demo aufgebaut:

- Der aufrufbare Unterprozess `InvoicePricing`, `price(Invoice)`, summiert die Positionen in `orderAmount`, führt einen
  Business Rule Task aus, bei dem **Inputs from** und **Results to** beide auf `in.invoice` stehen, und wendet dann
  die Rabatte an. Fehler werden in `errorCode` und `errorMessage` zurückgegeben.
- New DMN Rule hat die Entscheidungstabelle `invoice_discount` aus den Datenklassen `Invoice` (Eingabe) und
  `InvoiceDiscount` (Ausgabe) erzeugt. Sie hat 16 Regeln und die Hit Policy FIRST. Zwei ihrer Spalten berechnen
  Werte aus den Rechnungspositionen in FEEL: `count(invoice.lines[category = "Accessories"])` und
  `count(distinct values(invoice.lines.category))`.

## Setup

> Die Oberfläche ist hier mit ihren englischen Bezeichnungen beschrieben. In einem deutschen VS Code zeigt die
> Erweiterung deutsche Bezeichnungen, z. B. **Neue DMN-Regel erstellen** statt **New DMN Rule** oder
> **Entscheidungstabelle erstellen** statt **Create decision table**.

### 1. Installieren und konfigurieren

- **`dmn-rule-engine`**: der Konnektor mit eingebauter DMN-Engine.
- **`dmn-rule-engine-editor`** (optional): der Editor für Regeln im Browser. Er ist ein eigenes Projekt, weil er groß
  ist (11 MB). Deployen Sie ihn überall dort, wo Regeln im Browser bearbeitet werden, auch für das Portal. Der Market
  installiert ihn mit der Demo.
- **VS Code-Erweiterung *Axon Ivy DMN Rules*** (`dmn-rule-engine-vscode` in diesem Repository): bringt New DMN Rule.
  Installieren Sie sie neben der Erweiterung Axon Ivy Designer. Damit eine Tabelle aus Ihren Datenklassen entsteht,
  muss der Designer diese mit anderen Erweiterungen teilen.

Diese Variablen von `dmn-rule-engine` können Sie anpassen:

```yaml
@variables.yaml@
```

### 2. DMN-Regel erstellen

1. Klicken Sie in VS Code mit der rechten Maustaste auf eine Datei Ihres Projekts und wählen Sie **Axon Ivy › New ›
   New DMN Rule**, oder führen Sie **Axon Ivy: New DMN Rule** in der Befehlspalette aus. Geben Sie einen Namen ein,
   z. B. `member-discount`. Dadurch entsteht `dmn/<name>.dmn`.
2. Wählen Sie auf der Seite, die sich öffnet, eine Datenklasse als Eingabe und eine als Ausgabe, und klicken Sie auf
   **Create decision table**. **Skip** behält eine Standardtabelle mit einer Texteingabe und einer Textausgabe, die
   Sie umbenennen können.
3. Schreiben Sie Ihre Regeln im DMN-Editor oberhalb der Platzhalterregel.

Die Eingabe-Datenklasse wird zu einer Eingabe, z. B. `invoice`, mit einer Spalte pro Feld, auch für die Felder
verschachtelter Datenklassen (`invoice.customer.tier`). Die Ausgabe-Datenklasse erhält eine Spalte pro Feld. Felder
[nicht unterstützter Typen](#unterstützte-typen) werden ausgelassen.

Das Modell heißt wie seine Datei. Der Name muss in Ihrem Projekt und in den Projekten, die es benötigt, eindeutig
sein. Die Erweiterung prüft aber nur Ihr eigenes Projekt.

Sie können auch eine vorhandene `.dmn`-Datei in den Ordner `dmn` kopieren. Zum Bearbeiten von `.dmn`-Dateien in
VS Code verwenden Sie den
[Apache KIE DMN Editor für VS Code](https://marketplace.visualstudio.com/items?itemName=kie-group.vscode-extension-kogito-bundle).

### 3. Regel in einem Prozess verwenden

1. Fügen Sie einen **BusinessRuleTask** hinzu (*Extensions › Program Elements*).
2. Wählen Sie in der Maske eine **DMN decision**: `model › decision` oder `model › all decisions`. Die Auswahlliste
   zeigt die Entscheidungen aller `.dmn`-Dateien des Projekts mit ihren Eingaben und Ergebnissen.
3. Legen Sie in der Maske unter **Mapping** fest:
   - **Inputs from**: das Objekt, aus dem die Eingaben gelesen werden (z. B. `in.invoice`, `in` oder eine
     Berechnung).
   - **Results to**: das Objekt, in das die Ergebnisse geschrieben werden (z. B. `in.invoice` oder `in`). Bleibt das
     Feld leer, werden keine Ergebnisse geschrieben.

**Die Zuordnung erfolgt über Feldnamen:**

- **Eingaben:** Jede Eingabe liest das Feld mit demselben Namen (z. B. `orderAmount` → `in.invoice.orderAmount`).
  Gibt es nur eine Eingabe und kein passendes Feld, wird das ganze Objekt verwendet. So funktioniert die Eingabe
  `invoice`, die New DMN Rule erzeugt.
- **Ergebnisse:** Ein Ergebnis geht zuerst in das Feld mit dem Namen der Entscheidung. Sonst werden strukturierte
  Ergebnisse über die Namen der Ausgabespalten zugeordnet, und andere Felder behalten ihre Werte. Trifft beides nicht
  zu, wird das Ergebnis einer einzelnen Entscheidung zum Objekt selbst (z. B. eine Zahl für
  `in.invoice.discountPercent`).

**Prüfung vor der Ausführung:**

- Fehlende Felder oder unpassende Struktur- und Listentypen lösen `rule:engine:mapping` aus.
- Nicht verwendete Felder erzeugen eine Warnung im Runtime Log, einmal pro Element.

**Bestehende Elemente:** Elemente, die gespeichert wurden, bevor es **Inputs from** und **Results to** gab, ordnen
Felder weiterhin über den Namen in den gesamten Prozessdaten zu. Bis Sie diese Objekte festlegen, erscheint ein
Hinweis im Runtime Log.

### Unterstützte Typen

Typen werden in beide Richtungen zugeordnet:

| DMN | Prozessdaten |
| --- | --- |
| string | String |
| number | Number, Integer, Long, Short, Byte, Double, Float, BigDecimal, BigInteger und ihre primitiven Typen |
| boolean | Boolean, boolean |
| date | Date, java.time.LocalDate |
| time | Time, java.time.LocalTime |
| date and time | DateTime, java.util.Date, java.time.LocalDateTime |
| Struktur (Item Definition mit Komponenten) | eine Datenklasse: Jede Komponente wird dem Feld mit demselben Namen zugeordnet |
| Liste (Item Definition als Collection) | List oder java.util.List eines dieser Typen |

Ein im Modell definierter Typ zählt als sein Basistyp. Ein String mit erlaubten Werten ist zum Beispiel ein String.

- **Datums- und Zeitwerte** werden als ISO-Text ohne Zone gesendet: `2026-01-15`, `10:30:00`,
  `2026-01-15T10:30:00`. Ein Datum mit Uhrzeit gilt in der Zeitzone der Axon Ivy Engine. Ein Ergebnis vom Typ
  date and time mit Offset oder Zone wird in diese Zeitzone umgerechnet. Datum und Datum mit Uhrzeit werden
  ineinander umgewandelt: Ein Datum mit Uhrzeit liefert seinen Tag, und ein Datum wird zu einem Datum mit Uhrzeit um
  Mitternacht.
- **Zahlen:** Ein Ergebnis mit Nachkommastellen oder ein zu großes Ergebnis löst `rule:engine:mapping` aus, wenn sein
  Feld ganze Zahlen enthält, z. B. Integer oder Long.
- **Datenklassen** senden nur die Komponenten, die die DMN-Struktur deklariert. Fehlt eine Komponente in der
  Datenklasse, ist das ein Fehler. Eine Struktur, die in ein Feld vom Typ einer Datenklasse geschrieben wird, erzeugt
  ein neues Objekt dieser Datenklasse.
- **Leere Felder** werden als `null` gesendet.
- **Mehrere Treffer:** Hit Policies, die alle passenden Regeln liefern (COLLECT ohne Aggregation, RULE ORDER,
  OUTPUT ORDER), liefern eine Liste. Sie enthält die Zeilen, die eine Liste von Datenklassen füllen, oder die Werte
  der einzigen Spalte der Tabelle.

Andere Typen werden abgelehnt, auch innerhalb einer Struktur oder einer Liste:

- **Im Modell:** Zeitdauern (durations), Funktionen, `Any` sowie Eingaben oder Ergebnisse ohne Typ.
- **In den Prozessdaten:** jeder Feldtyp, der nicht in der Tabelle oben steht, z. B. ein Enum oder eine Duration,
  wenn ihm eine Eingabe oder ein Ergebnis zugeordnet ist. Ein solches Feld, das das Modell nicht verwendet, wird
  ignoriert.

Wo sie erkannt werden:

- New DMN Rule lässt Felder anderer Typen aus.
- Die Auswahlliste markiert Entscheidungen, die einen solchen Typ verwenden, als *not supported*.
- **Check** im Portal und im Editor meldet sie, und das Modell kann weder gespeichert noch aktiviert werden.
- Zur Laufzeit wird ein Modell mit einem solchen Typ nie gespeichert. Jeder Business Rule Task, der das Modell
  verwendet, schlägt mit `rule:engine:dmn` (Code `UNSUPPORTED_TYPE`) fehl, auch für eine Entscheidung, die die
  Auswahlliste nicht markiert.
- Prozessdaten, deren Typ nicht zum Modell passt, lösen `rule:engine:mapping` aus, mit der Stelle des Werts.

### Fehler und Nachvollziehbarkeit

Fangen Sie Fehler mit einem Error Boundary Event oder einem Error Start Event ab. Der Code `rule:engine` fängt alle
ab.

| BPMN-Fehler | Ursache |
| --- | --- |
| `rule:engine:timeout` | Die Engine hat nicht innerhalb von `com.axonivy.utils.dmn.rule.engine.timeoutSeconds` geantwortet. |
| `rule:engine:dmn` | Das Modell oder die Entscheidung ist unbekannt, es gibt keine aktive Version, die DMN-Datei ist ungültig oder verwendet einen nicht unterstützten Typ, oder die Auswertung ist fehlgeschlagen. Das Fehlerattribut `ruleEngineCode` enthält die Details, z. B. `NO_ACTIVE_VERSION`. |
| `rule:engine:mapping` | Es ist keine Entscheidung ausgewählt, es gibt kein Eingabeobjekt, ein Feld fehlt, ein Ergebnis passt nicht in sein Feld, oder ein Typ wird nicht unterstützt. |

Der Task wertet immer die **aktive** Version eines Modells aus und vermerkt diese Version am Case im Custom Field
`ruleVersion_<model>`:

```java
ivy.case.customFields().stringField("ruleVersion_invoice-discount").getOrNull()
```

### Regeln im Portal ändern

Läuft das Axon Ivy Portal im selben Security Context, sehen Portal-Administratoren (Rolle `AXONIVY_PORTAL_ADMIN`) in
den **Admin Settings** den Tab **Rule Management**. Ohne Rules Engine ist der Tab ausgeblendet, und das Portal
funktioniert wie bisher.

- Der Tab listet jedes gespeicherte Modell mit seiner aktiven Version sowie die `.dmn`-Dateien der Projekte, die noch
  nicht gespeichert sind.
- **Edit** öffnet den Editor-Dialog im Tab. Dafür ist `dmn-rule-engine-editor` nötig; fehlt er, weist der Tab darauf
  hin. **Check** prüft das Modell. **Save as draft** und **Save and activate** speichern eine neue Version mit dem
  aktuellen Benutzer als Autor. **Close** führt zurück zur Liste.
- **Show versions** listet alle Versionen. Dort können Sie Versionen öffnen, aktivieren oder zurückrollen.

Regelverantwortliche ändern Bedingungen und Ergebnisse. Ändert eine Version auch die **Felder** des Modells, also
seine Entscheidungen, deren Eingaben oder deren Ergebnisse, wird sie als Entwurf gespeichert und kann nicht aktiviert
werden, denn die Prozesse ordnen die Felder der `.dmn`-Datei des Projekts zu. Eine Komponente einer Struktur
hinzuzufügen, zu entfernen oder ihren Typ zu ändern, gilt als Feldänderung. Um eine solche Version zu aktivieren,
nimmt die Entwicklung dieselbe Änderung in der Projektdatei vor, passt die Business Rule Tasks an und deployt das
Projekt. **Show versions** zeigt, welche Felder eine Version ändert.

### Regeln in einem beliebigen Prozess bearbeiten

`dmn-rule-engine-editor` enthält den Dialog `com.axonivy.utils.dmn.rule.engine.editor.RuleEditor` mit dem
DMN-Editor von Apache KIE. Er öffnet die aktive Version eines Modells, eine angegebene Version oder die `.dmn`-Datei
des Projekts, wenn das Modell noch nicht gespeichert ist. Um eine Tabelle zu ändern, wählen Sie ihre Entscheidung im
Diagramm aus und klicken auf **Edit**. **Check**, **Save as draft** und **Save and activate** funktionieren wie im
Portal.

| Aufruf aus | So geht es |
| --- | --- |
| Prozess in einem Projekt, das `dmn-rule-engine-editor` benötigt | Dialog Call von `RuleEditor`, `start(String model, Integer version)`. Die Version null öffnet die aktive. |
| Link, oder Projekt ohne diese Abhängigkeit | Der Prozessstart `RuleEditor/editRule.ivp` mit den Parametern `model` und optional `version` |
| Axon Ivy Portal | **Edit** in Rule Management |

Vorerst kann jeder den Prozessstart öffnen. Eine Berechtigung folgt. Seine Cases und Tasks tragen das Custom Field
`HIDE`, damit das Portal sie nicht auflistet.

### Regelversionen

Jede Änderung erzeugt eine neue Version, und höchstens eine Version eines Modells ist aktiv.

| Status | Bedeutung |
| --- | --- |
| draft | Gespeichert, aber nicht freigegeben. Kann für einen Testlauf ausdrücklich ausgewertet werden. |
| approved | Freigegeben. Mit einem Gültigkeitsdatum wird sie zu diesem Zeitpunkt aktiv. |
| active | Beantwortet alle Auswertungen des Modells. |
| retired | Ersetzt oder zurückgezogen. Bleibt für ein Rollback verfügbar. |

**Speicherort.** Versionen sind Dateien im Dateibereich der Ivy-Anwendung: `rule-engine/<model>/` enthält
`versions.json` und die `.dmn`-Datei jeder Version. Sichern Sie sie mit dem Datenverzeichnis der Engine. Im Cluster
muss das Datenverzeichnis auf gemeinsamem Speicher liegen. Im Designer leert ein erneutes Deployment der Anwendung
den Dateibereich, daher gehen dort im Portal gespeicherte Versionen verloren.

**Projekt- und Live-Versionen.** Das Projekt liefert die erste Version, die Anwendung hält die Live-Versionen.

- Beim Start eines Projekts und bei jeder Änderung einer `.dmn`-Datei wird die Datei als Version mit der Quelle
  *project* gespeichert, außer derselbe Inhalt ist bereits gespeichert.
- Eine Projektversion wird aktiv, wenn noch keine Version aktiv ist oder wenn die aktive ebenfalls aus einem Projekt
  stammt. Während der Entwicklung ist eine gespeicherte Datei also mit der nächsten Auswertung live.
- Ein Deployment ersetzt nie eine Version, die im Portal oder über die API aktiviert wurde. Die Projektversion wird
  stattdessen als Entwurf gespeichert, damit Sie sie bewusst aktivieren können.
- Um die Live-Regeln zurück ins Projekt zu bringen, exportieren Sie die Version mit `RuleEngine.export`.

**Java-API**, für eine eigene Oberfläche zur Regelverwaltung:

```java
ModelVersion draft = RuleEngine.register("invoice-discount", dmnXml, "rule.editor", "Silver customers get 3%");
RuleEngine.approve("invoice-discount", draft.version());
RuleEngine.activate("invoice-discount", draft.version(), "rule.approver");            // sofort live
RuleEngine.activate("invoice-discount", draft.version(), "rule.approver", effective);  // live ab einem Datum
RuleEngine.rollback("invoice-discount", "rule.approver");                              // zurück zur vorherigen Version
List<ModelVersion> versions = RuleEngine.versions("invoice-discount");
```

### Entscheidungstabellen aus XLS migrieren

1. Wandeln Sie jede XLS-Entscheidungstabelle in eine `.dmn`-Datei um, mit einer Spalte pro Bedingung und Aktion und
   einer Regel pro Zeile. Ein KI-Assistent erledigt das gut. Prüfen Sie das Ergebnis im DMN-Editor.
2. Führen Sie dieselben Testfälle gegen die alten XLS-Regeln und das neue Modell aus. Einen Entwurf können Sie vor der
   Aktivierung mit `RuleEngine.evaluate(model, version, decision, input)` auswerten.
3. Eine Tabelle gilt erst als migriert, wenn die Ergebnisse identisch sind.
