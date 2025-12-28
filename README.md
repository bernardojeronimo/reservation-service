# Reservation Service

This repository contains the Reservation Service, one of the microservices in the Restaurant Project —
a distributed system composed of multiple Spring Boot services that work together to manage an online Restaurant.

Each microservice runs in its own container, communicating with others via REST APIs.

## Setup Restaurant network

````
docker network create restaurant-network
````