# OptiBlink

A Visible Light Communication (VLC) receiver system. Text messages are transmitted as light pulses (Morse-coded) from a mobile transmitter, captured and decoded by an Arduino, and streamed in real time into a web dashboard.

## How it works

1. A mobile app encodes a text message into Morse code and transmits it as light pulses.
2. A light sensor connected to an Arduino detects the pulses and decodes them back into text.
3. The decoded text is shown on an LCD and sent to the Arduino's Serial output over USB.
4. This Spring Boot application listens to the serial port on a background thread, reads each decoded line, and:
    - Saves it to a MySQL database (with character count, word count, timestamp)
    - Broadcasts it over WebSocket to any connected dashboard
5. A browser-based dashboard displays the latest message prominently, keeps a scrollable history, and updates live as new messages arrive.

Transmitter (light pulses) → Arduino (decode + LCD) → USB Serial

→ SerialListenerService (Java, background thread)

→ MySQL (persistence) + WebSocket broadcast

→ Browser dashboard (live updates)

## Hardware setup

### Components

- Arduino (Uno/Nano or compatible)
- LDR (light-dependent resistor) or photodiode, connected to digital pin 8
- 16x2 I2C LCD display

### Wiring

| Component | Arduino Pin |
|---|---|
| LDR / photodiode signal | Pin 8 |
| LCD (I2C) SDA | A4 (or board's SDA pin) |
| LCD (I2C) SCL | A5 (or board's SCL pin) |

### LCD I2C address

The sketch defaults to I2C address `0x27`. If the LCD shows nothing or stays blank, the module likely uses `0x3F` instead — change this line in `OptiBlink_Arduino.ino`:

```cpp
LiquidCrystal_I2C lcd(0x27, 16, 2);
```

Use an I2C scanner sketch if unsure which address your module uses.

### Timing calibration

```cpp
const int UNIT_TIME = 20;
```

This defines the base pulse width (in milliseconds) that the receiver uses to classify a flash as a dot, dash, letter gap, or word gap. It must roughly match the pulse timing used by the transmitter app. If decoded characters frequently show up as `*` (unrecognized), `UNIT_TIME` likely needs to be adjusted to match the transmitter's actual pulse speed.

### Receiver behavior

- The LDR input is read as **active-low** (inverted in code) to match how most phone flashlight apps pulse light.
- A short flash (0.5–2 time units) is read as a dot, a longer flash (2+ units) as a dash.
- A pause of 2.5+ units ends a letter; a pause of 5+ units inserts a word space.
- A longer silence (15+ units) flushes the full decoded message to Serial, which the Spring Boot backend then picks up.
- The decoded message also displays on the LCD's second row, wrapping after 16 characters.

### Arduino sketch location

The sketch lives at `arduino/OptiBlink_Arduino/OptiBlink_Arduino.ino` in this repository. Open the `.ino` file directly in Arduino IDE — the folder name must match the file name, which Arduino IDE requires.
## Screenshots

![Hardware Setup](docs/Screenshots/Hardware-setup.jpeg)

![Empty state](docs/Screenshots/Dash-Empty-Overview.png)
![Empty state](docs/Screenshots/Overview-1.png)
![Empty state](docs/Screenshots/Overview-2.png)
## Tech stack

- **Backend:** Java 22, Spring Boot 3.3, Spring Data JPA, Spring WebSocket (STOMP)
- **Serial communication:** jSerialComm
- **Database:** MySQL
- **Frontend:** Single-file HTML/CSS/JS dashboard (SockJS + STOMP client, no build step required)

## Setup

### Prerequisites

- Java 17+
- Maven
- MySQL Server running locally
- Arduino connected via USB, already programmed to print decoded messages to Serial (one message per line)

### 1. Create the database

```sql
CREATE DATABASE optiblink_db;
```

### 2. Set environment variables

The app reads database credentials and the serial port from environment variables (kept out of source control):

| Variable      | Required | Default | Description |
|---------------|---|---|---|
| `DB_USERNAME` | No | `root` | MySQL username |
| `db_PASSWORD` | **Yes** | — | MySQL password |
| `SERIAL_PORT` | No | `COM6` | Port the Arduino is connected to (e.g. `COM3` on Windows, `/dev/ttyUSB0` on Linux) |

**In IntelliJ:** Run → Edit Configurations → Environment variables → add the values above.

**In a terminal (Windows):**
```bash
set DB_PASSWORD=your_mysql_password
set SERIAL_PORT=COM6
```

**In a terminal (macOS/Linux):**
```bash
export DB_PASSWORD=your_mysql_password
export SERIAL_PORT=/dev/ttyUSB0
```


The app starts on `http://localhost:8080`. The `messages` table is created automatically on first run.

### 4. Open the dashboard

Go to `http://localhost:8080` in a browser. The dashboard connects over WebSocket and will show "Live" once connected. History loads automatically from the database; new messages appear in real time as the Arduino sends them.

> **Note:** Only one program can hold a serial port at a time. If you have the Arduino IDE's Serial Monitor open on the same port, close it before starting this application — otherwise the port will fail to open.

## API

| Method | Endpoint | Description |
|---|---|---|
| `GET` | `/api/messages` | Returns all saved messages |
| `DELETE` | `/api/messages/{id}` | Deletes a single message by ID |
| `DELETE` | `/api/messages` | Clears all message history |

WebSocket endpoint: `/ws-optiblink` · Broadcast topic: `/topic/inbox`

## Author

Prasad Dongare