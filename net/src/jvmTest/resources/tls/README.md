# Throwaway TLS fixtures

These certificates exist only to let `ClientTlsTest` run a real mutual-TLS handshake.
They were generated with the commands below and are committed so the test stays
deterministic and does not need `openssl` on the test host.

**Never use any of them for a real service, and never treat their presence here as a
template for storing production key material.** They are throwaway keys for a throwaway
CA that signs nothing outside this directory.

| File | Role |
|---|---|
| `ca.pem` | self-signed test CA (trust anchor for both sides) |
| `server.pem` / `server-key.pem` | `localhost` server leaf, signed by `ca.pem`, 10y |
| `client.pem` / `client-key.pem` | client leaf, signed by `ca.pem`, 10y |
| `client-bundle.pem` | `client.pem` + `client-key.pem` concatenated (the PEM mTLS input) |
| `client.p12` | same client identity as PKCS#12, password `changeit` |

`ca.pem` is the CA certificate only: the CA private key was deliberately not committed,
so this fixture set cannot be used to mint further certificates.

## Regenerating

```bash
openssl req -x509 -newkey rsa:2048 -keyout ca-key.pem -out ca.pem -days 3650 -nodes \
  -subj "/CN=Xinyi Relay test CA" -addext "basicConstraints=critical,CA:TRUE"
openssl req -newkey rsa:2048 -keyout server-key.pem -out server.csr -nodes -subj "/CN=localhost"
printf 'subjectAltName=DNS:localhost,IP:127.0.0.1\nextendedKeyUsage=serverAuth\n' > server.ext
openssl x509 -req -in server.csr -CA ca.pem -CAkey ca-key.pem -CAcreateserial \
  -out server.pem -days 3650 -extfile server.ext
openssl req -newkey rsa:2048 -keyout client-key.pem -out client.csr -nodes -subj "/CN=xinyi-test-client"
printf 'extendedKeyUsage=clientAuth\n' > client.ext
openssl x509 -req -in client.csr -CA ca.pem -CAkey ca-key.pem -CAcreateserial \
  -out client.pem -days 3650 -extfile client.ext
cat client.pem client-key.pem > client-bundle.pem
openssl pkcs12 -export -inkey client-key.pem -in client.pem -certfile ca.pem \
  -out client.p12 -passout pass:changeit
rm ca-key.pem *.csr ca.srl *.ext
```
