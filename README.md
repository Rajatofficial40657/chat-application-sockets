# Chat Application using Sockets (Java)

## Internship Details
| Field | Details |
|---|---|
| **Intern ID** | CIS354 |
| **Full Name** | Rajat Rajput |
| **No. of Weeks** | 4 Weeks |
| **Project Name** | Chat Application (Sockets) |
| **Domain** | Java Programming |
| **Company** | Codtech IT Solutions |

## Project Scope
A multi-user, real-time chat application built with **Java Sockets (TCP)** and **Java Swing**.
One server accepts many clients at the same time; each client has a chat window where messages
from all users appear instantly.

## Features
- Multiple clients connected at once (one thread per client on the server)
- Real-time group chat with timestamps
- Unique usernames (2-15 letters, digits or `_`); duplicates and invalid names are rejected
- Join / leave notifications
- Live **Online users** list
- Private messages: `/pm <user> <message>` (or double-click a user in the list)
- `/quit` or closing the window disconnects cleanly
- Friendly errors when the server is not running

## Project Structure
```
ChatApplication/
├── src/com/codtech/chat/
│   ├── ChatServer.java    # Server: accepts clients, broadcasts messages
│   └── ChatClient.java    # Swing chat window for each user
├── test/ChatServerTest.java   # Automated test (12 checks)
├── docs/DOCUMENTATION.md
├── screenshots/
├── README.md
└── .gitignore
```

## How to Run
Requires **JDK 11 or later**. Open the project folder in Command Prompt.

**1. Compile (once)**
```
mkdir out
javac -encoding UTF-8 -d out src/com/codtech/chat/*.java
```

**2. Start the server** (keep this window open)
```
java -cp out com.codtech.chat.ChatServer
```

**3. Start each client** (open a new Command Prompt for every user)
```
java -cp out com.codtech.chat.ChatClient
```
Enter `localhost`, port `5000` and a username. Run it again in another window with a different
username to chat between two users.

To chat across computers on the same Wi-Fi, run the server on one PC and enter that PC's
IP address (find it with `ipconfig`) as the server address on the other PCs.

### Run the test
```
javac -encoding UTF-8 -d out src/com/codtech/chat/*.java test/ChatServerTest.java
java -cp out ChatServerTest
```

## Screenshots
![Chat window](screenshots/chat1.png)
![Second user](screenshots/chat2.png)
![Server console](screenshots/server.png)
