package server;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import dataaccess.DataAccess;
import dataaccess.DataAccessException;
import dataaccess.sql.DatabaseDataAccess;
import handlers.DatabaseHandler;
import handlers.GameHandler;
import handlers.UserHandler;
import handlers.WebSocketHandler;
import io.javalin.*;
import service.DatabaseService;
import service.GameService;
import service.ServiceException;
import service.UserService;
import websocket.commands.MakeMoveCommand;
import websocket.commands.UserGameCommand;

import java.util.Map;

public class Server {

    private final Javalin javalin;

    public Server() {
        // construct all of the stuff we need
        // DAO
        DataAccess dataAccess;
        try {
            dataAccess = new DatabaseDataAccess();
        } catch (DataAccessException ex) {
            throw new RuntimeException("failed to initialize database", ex);
        }

        // Services
        UserService userService = new UserService(dataAccess);
        DatabaseService databaseService = new DatabaseService(dataAccess);
        GameService gameService = new GameService(dataAccess);

        // Handlers
        UserHandler userHandler = new UserHandler(userService);
        DatabaseHandler databaseHandler = new DatabaseHandler(databaseService);
        GameHandler gameHandler = new GameHandler(gameService);
        WebSocketHandler webSocketHandler = new WebSocketHandler(gameService);

        javalin = Javalin.create(config -> config.staticFiles.add("web"));

        Gson serializer = new Gson();
        javalin.exception(ServiceException.class, (exception, context) ->
                context.status(exception.getStatusCode()).contentType("application/json")
                        .result(serializer.toJson(Map.of("message", "Error: " + exception.getMessage()))));
        javalin.exception(JsonParseException.class, (exception, context) ->
                context.status(400).contentType("application/json")
                        .result(serializer.toJson(Map.of("message", "Error: bad request"))));
        javalin.exception(DataAccessException.class, (exception, context) ->
                context.status(500).contentType("application/json")
                        .result(serializer.toJson(Map.of("message", "Error: internal passoff.server error"))));

        // endpoints and exception handlers here. Each just points things to their proper functions
        javalin.post("/user", userHandler::registerUser);
        javalin.post("/session", userHandler::loginUser);
        javalin.delete("/session", userHandler::logoutUser);
        javalin.delete("/db", databaseHandler::clear);
        javalin.post("/game", gameHandler::createGame);
        javalin.get("/game", gameHandler::listGames);
        javalin.put("/game", gameHandler::joinGame);

        // websocket stuff goes here
        javalin.ws("/ws", ws -> {
            ws.onConnect(ctx -> {
                ctx.enableAutomaticPings();
                System.out.println("WebSocket connected");
            });
            ws.onMessage(ctx -> { //this is not from the example this is to get it to match the JSON expectation of the tool
                UserGameCommand command = new Gson().fromJson(ctx.message(), UserGameCommand.class); //deserialize to an object
                switch (command.getCommandType()){
                    case CONNECT -> webSocketHandler.connect(ctx, command);

                    case MAKE_MOVE -> webSocketHandler.make_move(ctx, new Gson().fromJson(ctx.message(), MakeMoveCommand.class));

                    case LEAVE -> webSocketHandler.leave_game(ctx, command);

                    case RESIGN -> webSocketHandler.resign(ctx, command);

                    default -> throw new IllegalStateException("Unexpected value: " + command.getCommandType());
                }

            });
            ws.onClose(ctx -> System.out.println("WebSocket closed"));
        }); // so I don't super understand how this code works, but it was the example on masteryLS and it works...
        // Like I understand that it establishes a websocket with javalin.ws, and I know that there's a lambda function going on
        // here but I guess i just struggle to understand the workings of the library
    }

    public int run(int desiredPort) {
        javalin.start(desiredPort);
        return javalin.port();
    }

    public void stop() {
        javalin.stop();
    }
}
