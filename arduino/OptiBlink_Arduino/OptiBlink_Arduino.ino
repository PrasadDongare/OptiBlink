#include <Wire.h>
#include <LiquidCrystal_I2C.h>

const int LDR_PIN = 8;
const int UNIT_TIME = 20;

LiquidCrystal_I2C lcd(0x27, 16, 2);

const int DICT_SIZE = 40;

const char* morseDictionary[DICT_SIZE] = {
  ".-", "-...", "-.-.", "-..", ".", "..-.", "--.", "....", "..",
  ".---", "-.-", ".-..", "--", "-.", "---", ".--.", "--.-", ".-.",
  "...", "-", "..-", "...-", ".--", "-..-", "-.--", "--..",
  "-----", ".----", "..---", "...--", "....-",
  ".....", "-....", "--...", "---..", "----.",
  ".-.-.-", "--..--", "..--..", "-..-."
};

const char charDictionary[DICT_SIZE] = {
  'A', 'B', 'C', 'D', 'E', 'F', 'G', 'H', 'I', 'J', 'K', 'L', 'M',
  'N', 'O', 'P', 'Q', 'R', 'S', 'T', 'U', 'V', 'W', 'X', 'Y', 'Z',
  '0', '1', '2', '3', '4', '5', '6', '7', '8', '9',
  '.', ',', '?', '/'
};

String currentLetterCode = "";
String decodedMessage = "";
String pcBuffer = "";
unsigned long highStartTime = 0;
unsigned long lowStartTime = 0;
bool lastState = LOW;
bool isNewTransmission = true;

void setup() {
  pinMode(LDR_PIN, INPUT);
  Serial.begin(9600);

  lcd.init();

  for (int i = 0; i < 5; i++) {
    lcd.backlight();
    lcd.setCursor(0, 0);
    lcd.print("PVPIT 2026 ENTC ");
    lcd.setCursor(0, 1);
    delay(600);

    lcd.noBacklight();
    lcd.clear();
    delay(400);
  }

  lcd.backlight();
  lcd.setCursor(0, 0);
  lcd.print("OptiBlink Ready ");
  delay(2000);
  lcd.clear();

  lcd.setCursor(0, 0);
  lcd.print("Received message");
}

void loop() {
  bool currentState = !digitalRead(LDR_PIN);
  unsigned long currentTime = millis();

  if (currentState == HIGH && lastState == LOW) {
    unsigned long lowDuration = currentTime - lowStartTime;
    highStartTime = currentTime;
    lastState = HIGH;

    if (currentLetterCode.length() > 0 && lowDuration >= (UNIT_TIME * 2.5)) {
      decodeMorseCharacter();
    }
    if (lowDuration >= (UNIT_TIME * 5.0)) {
      appendCharacter(' ');
    }
  }
  else if (currentState == LOW && lastState == HIGH) {
    unsigned long highDuration = currentTime - highStartTime;
    lowStartTime = currentTime;
    lastState = LOW;

    if (highDuration >= (UNIT_TIME * 0.5) && highDuration < (UNIT_TIME * 2.0)) {
      currentLetterCode += ".";
    }
    else if (highDuration >= (UNIT_TIME * 2.0)) {
      currentLetterCode += "-";
    }
  }

  if (currentState == LOW && currentLetterCode.length() > 0 && (currentTime - lowStartTime) > (UNIT_TIME * 4)) {
    decodeMorseCharacter();
  }

  if (currentState == LOW && pcBuffer.length() > 0 && (currentTime - lowStartTime) > (UNIT_TIME * 15)) {
    Serial.println(pcBuffer);
    pcBuffer = "";
    isNewTransmission = true;
  }
}

void decodeMorseCharacter() {
  char decodedChar = '*';

  for (int i = 0; i < DICT_SIZE; i++) {
    if (currentLetterCode == morseDictionary[i]) {
      decodedChar = charDictionary[i];
      break;
    }
  }

  appendCharacter(decodedChar);
  currentLetterCode = "";
}

void appendCharacter(char c) {
  if (isNewTransmission) {
    decodedMessage = "";
    lcd.setCursor(0, 1);
    lcd.print("                ");
    isNewTransmission = false;
  }

  pcBuffer += c;

  if (decodedMessage.length() >= 16) {
    decodedMessage = "";
    lcd.setCursor(0, 1);
    lcd.print("                ");
  }

  decodedMessage += c;

  lcd.setCursor(0, 1);
  lcd.print(decodedMessage);
}
