package client.webSocket;

import chess.ChessGame;
import client.ClientMain;
import com.google.gson.Gson;
import jakarta.websocket.*;
import websocket.commands.UserGameCommand;
import websocket.messages.LoadGameMessage;
import websocket.messages.NotificationMessage;
import websocket.messages.ErrorMessage;
import websocket.messages.ServerMessage;

import java.io.IOException;
import java.net.URI;
import java.net.URL;

public class WebSocketFacade extends Endpoint {

    Gson gson = new Gson();
    private Session session;

    public WebSocketFacade(int port) throws DeploymentException, IOException { // TODO: figure out what DeploymentException is representative of
        String url = "http://localhost:" + port;
        String webSocketURL = url.replace("http", "ws");
        URI webSocketURI = URI.create(webSocketURL + "/ws"); // we need this to open the connection

        WebSocketContainer container = ContainerProvider.getWebSocketContainer();

        this.session = container.connectToServer(this, webSocketURI);
    }

    @Override
    public void onOpen(Session session, EndpointConfig endpointConfig) {
        session.addMessageHandler(String.class, this::handleMessage); // the message handler will take in any arbitrary message and will point it to handleMessage
    }

    public boolean sendCommand(UserGameCommand command){
        try {
            session.getBasicRemote().sendText(gson.toJson(command));
            return true;
        } catch (IOException e) {
            System.out.println("Command unsuccessful: " + e.toString());
            return false;
        }
    }

    public void close() throws IOException {
        session.close();
    }

    private void handleMessage(String json) {
        ServerMessage message = gson.fromJson(json, ServerMessage.class);

        // now that the message is deserialized we can see what's inside
        switch(message.getServerMessageType()){
            case LOAD_GAME -> handleLoadGame(gson.fromJson(json, LoadGameMessage.class));
            case NOTIFICATION -> {
                NotificationMessage notification = gson.fromJson(json, NotificationMessage.class);
                System.out.println(notification.getMessage());
            }
            case ERROR -> {
                ErrorMessage error = gson.fromJson(json, ErrorMessage.class);
                System.out.println(error.getErrorMessage());
            }
            default -> System.out.println("Received an unimplementd server message of type: " + message.getServerMessageType().toString());
        }
    }

    private void handleLoadGame(LoadGameMessage message){
        ChessGame newGame = message.getGame();
        ClientMain.updateGame(newGame);
    }
}
