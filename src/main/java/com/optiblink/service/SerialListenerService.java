package com.optiblink.service;

import com.fazecast.jSerialComm.SerialPort;
import com.fazecast.jSerialComm.SerialPortDataListener;
import com.fazecast.jSerialComm.SerialPortEvent;
import com.optiblink.config.SerialPortProperties;
import com.optiblink.entity.Message;
import com.optiblink.repository.MessageRepository;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;

@Service
public class SerialListenerService {

    private static final Logger log = LoggerFactory.getLogger(SerialListenerService.class);
    private static final String TOPIC_DESTINATION = "/topic/inbox";

    private final SerialPortProperties serialPortProperties;
    private final MessageRepository messageRepository;
    private final SimpMessagingTemplate messagingTemplate;

    private SerialPort serialPort;
    private InputStream inputStream;

    private final StringBuilder lineBuffer = new StringBuilder();

    public SerialListenerService(SerialPortProperties serialPortProperties,
                                 MessageRepository messageRepository,
                                 SimpMessagingTemplate messagingTemplate) {
        this.serialPortProperties = serialPortProperties;
        this.messageRepository = messageRepository;
        this.messagingTemplate = messagingTemplate;
    }

    @PostConstruct
    public void startListening() {
        String portName = serialPortProperties.getPort();
        int baudRate = serialPortProperties.getBaudRate();

        serialPort = SerialPort.getCommPort(portName);
        serialPort.setBaudRate(baudRate);

        serialPort.setNumDataBits(8);
        serialPort.setNumStopBits(SerialPort.ONE_STOP_BIT);
        serialPort.setParity(SerialPort.NO_PARITY);

        serialPort.setComPortTimeouts(SerialPort.TIMEOUT_READ_SEMI_BLOCKING, 0, 0);

        boolean opened = serialPort.openPort();
        if (!opened) {
            log.error("Failed to open serial port '{}'. Is the Arduino connected and the port free?", portName);
            return;
        }

        inputStream = serialPort.getInputStream();

        log.info("OptiBlink: serial port '{}' opened at {} baud. Listening for incoming VLC data...", portName, baudRate);

        serialPort.addDataListener(new SerialPortDataListener() {
            @Override
            public int getListeningEvents() {
                return SerialPort.LISTENING_EVENT_DATA_AVAILABLE;
            }

            @Override
            public void serialEvent(SerialPortEvent event) {
                if (event.getEventType() != SerialPort.LISTENING_EVENT_DATA_AVAILABLE) {
                    return;
                }
                readAvailableData();
            }
        });
    }

    private void readAvailableData() {
        try {
            int available = serialPort.bytesAvailable();
            if (available <= 0) {
                return;
            }

            byte[] readBuffer = new byte[available];
            int numRead = inputStream.read(readBuffer);
            if (numRead <= 0) {
                return;
            }

            String chunk = new String(readBuffer, 0, numRead, StandardCharsets.UTF_8);
            lineBuffer.append(chunk);
            extractAndProcessCompleteLines();

        } catch (IOException e) {
            log.error("Error reading from serial port: {}", e.getMessage(), e);
        }
    }

    private void extractAndProcessCompleteLines() {
        int newlineIndex;
        while ((newlineIndex = lineBuffer.indexOf("\n")) != -1) {
            String rawLine = lineBuffer.substring(0, newlineIndex);
            lineBuffer.delete(0, newlineIndex + 1);

            String cleanLine = rawLine.replace("\r", "").trim();
            if (!cleanLine.isEmpty()) {
                processReceivedLine(cleanLine);
            }
        }
    }

    private void processReceivedLine(String content) {
        try {
            log.info("Raw line received from serial port: \"{}\"", content);

            Message message = Message.builder()
                    .messageContent(content)
                    .characterCount(content.length())
                    .wordCount(countWords(content))
                    .receivedAt(LocalDateTime.now())
                    .build();

            Message saved = messageRepository.save(message);
            log.info("Saved message id={} ({} chars, {} words): \"{}\"",
                    saved.getId(), saved.getCharacterCount(), saved.getWordCount(), saved.getMessageContent());

            messagingTemplate.convertAndSend(TOPIC_DESTINATION, saved);

        } catch (Exception e) {

            log.error("Failed to process received line '{}': {}", content, e.getMessage(), e);
        }
    }

    private int countWords(String text) {
        String trimmed = text.trim();
        if (trimmed.isEmpty()) {
            return 0;
        }
        return trimmed.split("\\s+").length;
    }

    @PreDestroy
    public void stopListening() {
        if (serialPort != null && serialPort.isOpen()) {
            serialPort.closePort();
            log.info("OptiBlink: serial port closed.");
        }
    }

}