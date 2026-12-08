# Test Instructions

## General Instructions
Complete as much of the test as you can in the allotted time. Don't worry if you don't get everything working perfectly. We are more interested in the process than we are with the final result.
For questions, contact the assignment coordinators through the approved recruiting channel.

## The Test
1. SSH to the Linux server as the test user using the SSH key that you provided to us
    - Verify that you are able to sudo as the root user
2. Install Docker on the server
3. Install Zulip on the server using Docker
    - Zulip is an open-source chat server, similar in functionality to Slack
    - More info can be found at https://zulip.com/
4. Familiarize yourself OpenWeather REST API and the Zulip REST API
    - OpenWeather is a public API for getting weather data
    - More info can be found at https://openweathermap.org
5. Create a Go application that reads weather data from OpenWeather REST API (you can use the provided API key below) and publishes a weather forecast to a topic in a #weather stream in Zulip on a periodic basis. The program should run in a Docker container and be configurable such that you can modify:
    - The location for the weather forecast
    - The frequency that the forecast is published to the weather channel
6. Write a Docker Compose file to manage the application stack

## Stretch Goals
If you have the time and/or ambition, you can attempt one or more of the following stretch goals:
- Instead of having a pre-configured location and time frequency, can you make the program interactive through the Zulip chat? Can you modify the program such that a user can type a location name into a topic in the #weather stream and have the program reply to the user with the weather forecast for that location?

## Helpful Information
- Linux server information is supplied out of band. Do not commit hostnames, IP
  addresses, usernames, or SSH details to the repository.
- Supply the OpenWeather credential through the `OPENWEATHER_API_KEY`
  environment variable. Never commit the actual value.
