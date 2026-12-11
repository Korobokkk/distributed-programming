# SOAP Client

The SOAP client reuses the existing Swing `ClientWindow` from `shared-client`, but uses its own
`SoapClient` transport implementation. It sends SOAP 1.1 XML over HTTP and does not open a TCP
socket connection to the Socket Server.

The `protocol.Message` classes are a transport-neutral in-process event model consumed by the
existing GUI. They are not serialized or sent over SOAP; the SOAP wire contract is XML.

## Run

Start the SOAP server first, then from the repository root:

```bash
mvn -pl lab-02-soap/soap-client exec:java
```

The GUI defaults to `127.0.0.1:8080`. Multiple client windows can connect to the same server.
