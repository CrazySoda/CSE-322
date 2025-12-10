from 2105143/

rm -rf bin
mkdir -p bin
javac -d bin $(find src -name "*.java")

from terminal-1:
java -cp bin server.ServerMain

from terminal-2:
java -cp bin client.ClientMain

