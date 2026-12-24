package com.janeullah.healthinspectionrecords.config;

import com.janeullah.healthinspectionrecords.services.external.NorthEastGeorgiaWebPageDownloadService;
import com.janeullah.healthinspectionrecords.services.external.heroku.HerokuBonsaiServices;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.context.annotation.Configuration;

// Register external clients in the full application, outside MVC/JPA test slices.
@Configuration(proxyBeanMethods = false)
@EnableFeignClients(clients = {
    NorthEastGeorgiaWebPageDownloadService.class,
    HerokuBonsaiServices.class
})
public class ExternalClientsConfiguration {
}
