package com.janeullah.healthinspectionrecords.services.external.firebase;

import com.google.firebase.FirebaseApp;
import com.google.firebase.FirebaseOptions;
import com.google.auth.oauth2.GoogleCredentials;
import com.google.firebase.database.*;
import com.janeullah.healthinspectionrecords.constants.FirebaseNodeNames;
import com.janeullah.healthinspectionrecords.domain.dtos.County;
import com.janeullah.healthinspectionrecords.domain.dtos.FlattenedInspectionReport;
import com.janeullah.healthinspectionrecords.domain.dtos.FlattenedRestaurant;
import com.janeullah.healthinspectionrecords.domain.entities.Restaurant;
import com.janeullah.healthinspectionrecords.services.external.aws.AmazonS3ClientForFirebaseOperations;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import jakarta.annotation.PostConstruct;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Author: jane Date: 4/14/2017
 * https://github.com/firebase/quickstart-java/blob/master/database/src/main/java/com/google/firebase/quickstart/Database.java
 */
@Slf4j
@Service
public class FirebaseInitialization {
    private DatabaseReference database;
    private FirebaseDataProcessing firebaseDataProcessing;
    private AmazonS3ClientForFirebaseOperations amazonS3ClientForFirebaseOperations;

    @Value("${NEGA_FIREBASE_DB:}")
    private String negaFirebaseDbUrl;

    @Value("${integrations.enabled:false}")
    private boolean integrationsEnabled;

    @Autowired
    public FirebaseInitialization(
            FirebaseDataProcessing firebaseDataProcessing,
            AmazonS3ClientForFirebaseOperations amazonS3ClientForFirebaseOperations) {
        this.firebaseDataProcessing = firebaseDataProcessing;
        this.amazonS3ClientForFirebaseOperations = amazonS3ClientForFirebaseOperations;
    }

    /**
     * This is used by Spring to initialized the database reference for firebase
     */
    @SuppressWarnings("unused")
    @PostConstruct
    private void connectToFirebaseApp() {
        if (!integrationsEnabled) return;
        if (negaFirebaseDbUrl.isBlank() || !negaFirebaseDbUrl.startsWith("https://")) {
            throw new IllegalStateException("An explicit HTTPS Firebase database URL is required");
        }
        try (InputStream input = amazonS3ClientForFirebaseOperations.getFirebaseCredentials()) {
            FirebaseOptions options = getFirebaseOptions(input);
            FirebaseApp.initializeApp(options);
            database = FirebaseDatabase.getInstance().getReference("nega");
        } catch (Exception error) {
            // Provider errors can contain sensitive request or credential details.
            throw new IllegalStateException("Firebase integration initialization failed");
        }
    }

    private FirebaseOptions getFirebaseOptions(InputStream serviceAccount) throws IOException {
        return FirebaseOptions.builder()
            .setCredentials(GoogleCredentials.fromStream(serviceAccount))
            .setDatabaseUrl(negaFirebaseDbUrl)
            .build();
    }

    public boolean isDatabaseInitialized() {
        return getDatabase().isPresent();
    }

    private Optional<DatabaseReference> getDatabase() {
        return Optional.ofNullable(database);
    }

    public boolean readRecordsFromLocalAndWriteToRemote() {
        if (database == null) return false;
        try {
            Map<String, List<Restaurant>> mapOfCountiesToRestaurants = saveFlattenedCounties();
            Map<String, FlattenedRestaurant> restaurantData =
                    saveFlattenedRestaurants(mapOfCountiesToRestaurants);
            saveFlattenedViolations(restaurantData);
            return true;
        } catch (Exception e) {
            log.error("Exception encountered during readRecordsFromLocalAndWriteToRemote", e);
        }
        return false;
    }

    private void saveFlattenedViolations(Map<String, FlattenedRestaurant> restaurantData) {
        DatabaseReference violationsRef = database.child(FirebaseNodeNames.VIOLATIONS.getNodeName());
        Map<String, FlattenedInspectionReport> violationsData =
                firebaseDataProcessing.createAndRetrieveViolations(restaurantData);
        DatabaseReference.CompletionListener listener =
                getCompletionListener(FirebaseNodeNames.VIOLATIONS.getNodeName(), violationsData);
        violationsRef.setValue(violationsData, listener);
    }

    private Map<String, List<Restaurant>> saveFlattenedCounties() {
        DatabaseReference countiesRef = database.child(FirebaseNodeNames.COUNTIES.getNodeName());
        Map<String, List<Restaurant>> mapOfCountiesToRestaurants = new HashMap<>();
        Map<String, County> countiesAndRestaurants =
                firebaseDataProcessing.createAndRetrieveMapOfCounties(mapOfCountiesToRestaurants);
        DatabaseReference.CompletionListener listener =
                getCompletionListener(FirebaseNodeNames.COUNTIES.getNodeName(), countiesAndRestaurants);
        countiesRef.setValue(countiesAndRestaurants, listener);
        return mapOfCountiesToRestaurants;
    }

    private Map<String, FlattenedRestaurant> saveFlattenedRestaurants(
            Map<String, List<Restaurant>> mapOfCountiesToRestaurants) {
        DatabaseReference restaurantsRef = database.child(FirebaseNodeNames.RESTAURANTS.getNodeName());
        Map<String, FlattenedRestaurant> restaurantData =
                firebaseDataProcessing.flattenMapOfRestaurants(mapOfCountiesToRestaurants);
        DatabaseReference.CompletionListener listener =
                getCompletionListener(FirebaseNodeNames.RESTAURANTS.getNodeName(), restaurantData);
        restaurantsRef.setValue(restaurantData, listener);
        return restaurantData;
    }

    private DatabaseReference.CompletionListener getCompletionListener(String desc, Map data) {
        return (databaseError, databaseReference) -> {
            if (databaseError != null) {
                log.error("Data  for child ({}) could not be saved - {}", desc, databaseError.getMessage());
            } else {
                log.info("Data for child ({} of size {}) saved successfully.", desc, data.size());
            }
        };
    }

    public void printCounties() {
        getDatabase()
                .ifPresent(
                        databaseReference -> {
                            final DatabaseReference negaChildDBReference = databaseReference.child("counties");
                            negaChildDBReference
                                    .orderByKey()
                                    .addChildEventListener(
                                            new ChildEventListener() {
                                                @Override
                                                public void onChildAdded(DataSnapshot dataSnapshot, String prevChildKey) {
                                                    County county = dataSnapshot.getValue(County.class);
                                                    log.debug(
                                                            "County: {}, County Restaurant Size: {}, Key: {}, Snapshot size: {}",
                                                            county.getName(),
                                                            county.getRestaurants().size(),
                                                            dataSnapshot.getKey(),
                                                            dataSnapshot.getChildrenCount());
                                                }

                                                @Override
                                                public void onChildChanged(DataSnapshot dataSnapshot, String s) {
                                                    /*
                                                     *
                                                     * To be completed at a later date
                                                     */
                                                }

                                                @Override
                                                public void onChildRemoved(DataSnapshot dataSnapshot) {
                                                    /*
                                                     *
                                                     * To be completed at a later date
                                                     */
                                                }

                                                @Override
                                                public void onChildMoved(DataSnapshot dataSnapshot, String s) {
                                                    /*
                                                     *
                                                     * To be completed at a later date
                                                     */
                                                }

                                                @Override
                                                public void onCancelled(DatabaseError databaseError) {
                                                    /*
                                                     *
                                                     * To be completed at a later date
                                                     */
                                                }
                                            });
                        });
    }
}
