# A justfile :3

build:
    ./gradlew build

clean:
    ./gradlew clean

mergeJars:
    ./gradlew mergeJars

fabricClient:
    ./gradlew :fabric:runClient

fabricServer:
    ./gradlew :fabric:runServer

neoforgeClient:
    ./gradlew :neoforge:runClient

neoforgeServer:
    ./gradlew :neoforge:runServer
