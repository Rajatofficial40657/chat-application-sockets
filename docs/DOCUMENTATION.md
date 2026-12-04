# Documentation - Chat Application

## Architecture
Client-server model over **TCP**.

- `ChatServer` opens a `ServerSocket` on port 5000. For every accepted connection it starts a new
  `Thread` running a `ClientHandler`, so many users can chat simultaneously.
- A shared `ConcurrentHashMap<username, ClientHandler>` stores who is online. It is thread-safe,
  so handlers can add/remove users while others broadcast.
- `ChatClient` is a Swing window. A background reader thread listens to the socket and updates the
  screen through `SwingUtilities.invokeLater`, so the GUI never freezes.

## Protocol (one UTF-8 text line per message)
| Direction | Line | Meaning |
|---|---|---|
| Server -> Client | `NAME?` | asks for a username |
| Server -> Client | `OK` / `TAKEN` / `INVALID` | login result |
| Server -> Client | `MSG|text` | a line to show in the chat |
| Server -> Client | `USERS|a,b,c` | updated online list |
| Client -> Server | `text` | public message |
| Client -> Server | `/pm user text` | private message |
| Client -> Server | `/quit` | leave |

## Flow
1. Client connects -> server sends `NAME?`.
2. Client sends a username; server validates and answers.
3. Server announces the join and sends the new user list to everybody.
4. Messages are read line by line and broadcast (or sent privately).
5. On `/quit` or a dropped connection the server removes the user and announces it.

## Testing
`test/ChatServerTest.java` starts a real server and two socket clients and checks login rules,
duplicate names, broadcast, private messages, offline users and leave notices.
