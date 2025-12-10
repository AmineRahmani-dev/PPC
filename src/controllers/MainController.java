package controllers;

import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import models.Plane;
import synchronisation.*;

import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;


public class MainController {

    @FXML private ChoiceBox<String> syncChoice;
    @FXML private ListView<String> runwayList;
    @FXML private ListView<String> gateList;
    @FXML private ListView<String> arrivalQueueList;
    @FXML private ListView<String> departureQueueList;
    @FXML private TextArea logArea;

    @FXML private Slider speedSlider;
    @FXML private Label speedLabel;

    private AirportSynchronization airport;
    private int numRunways = 2;
    private int numGates = 4;
    private volatile int simulationSpeed = 1000;

    @FXML
    public void initialize() {
        syncChoice.getItems().addAll("Semaphore", "Monitor");
        syncChoice.setValue("Semaphore");

        // Slider pour vitesse
        speedSlider.setMin(100);
        speedSlider.setMax(3000);
        speedSlider.setValue(simulationSpeed);
        speedSlider.valueProperty().addListener((obs, oldVal, newVal) -> {
            simulationSpeed = newVal.intValue();
            speedLabel.setText(simulationSpeed + " ms");
        });

        initAirport();

        syncChoice.getSelectionModel().selectedItemProperty().addListener((obs, oldVal, newVal) -> initAirport());
    }

    private void initAirport() {
        BiConsumer<List<Boolean>, List<Boolean>> uiUpdater = this::updateUI;

        // Mise à jour des queues en affichant les noms des avions
        BiConsumer<List<Plane>, List<Plane>> queueUpdater = (arrivals, departures) -> updateQueuesUI(
                arrivals.stream().map(Plane::getName).toList(),
                departures.stream().map(Plane::getName).toList()
        );

        Consumer<String> logger = this::log;

        if ("Semaphore".equals(syncChoice.getValue())) {
            airport = new SemaphoreVersion(numRunways, numGates, uiUpdater, queueUpdater, logger, this);
        } else {
            airport = new MonitorVersion(numRunways, numGates, uiUpdater, queueUpdater, logger, this);
        }
        log("Mécanisme choisi : " + syncChoice.getValue());
    }

    @FXML
    private void addArrivalPlane() {
        Plane plane = new Plane("Avion-A" + System.currentTimeMillis(), airport, true);
        plane.start();
        log("Avion ajouté pour arrivée: " + plane.getName());
    }

    @FXML
    private void addDeparturePlane() {
        Plane plane = new Plane("Avion-D" + System.currentTimeMillis(), airport, false);
        plane.start();
        log("Avion ajouté pour départ: " + plane.getName());
    }

    private void updateUI(List<Boolean> runways, List<Boolean> gates) {
        Platform.runLater(() -> {
            runwayList.getItems().clear();
            for (int i = 0; i < runways.size(); i++) {
                runwayList.getItems().add("Piste " + i + ": " + (runways.get(i) ? "Occupée" : "Libre"));
            }

            gateList.getItems().clear();
            for (int i = 0; i < gates.size(); i++) {
                gateList.getItems().add("Porte " + i + ": " + (gates.get(i) ? "Occupée" : "Libre"));
            }
        });
    }

    private void updateQueuesUI(List<String> arrivals, List<String> departures) {
        Platform.runLater(() -> {
            arrivalQueueList.getItems().setAll(arrivals);
            departureQueueList.getItems().setAll(departures);
        });
    }

    public void log(String msg) {
        Platform.runLater(() -> logArea.appendText(msg + "\n"));
    }

    public void delay() {
        try {
            Thread.sleep(simulationSpeed);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    public int getSimulationSpeed() {
        return simulationSpeed;
    }
}
