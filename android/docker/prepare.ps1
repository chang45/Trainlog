param([Parameter(Mandatory)][ipaddress]$Address, [string]$OpenSSL = 'C:\Program Files\Git\usr\bin\openssl.exe')
$ErrorActionPreference='Stop'
$ip=$Address.IPAddressToString
if ($ip -notmatch '^(10\.|192\.168\.|172\.(1[6-9]|2[0-9]|3[01])\.)') { throw '仅支持局域网 IPv4 地址' }
Push-Location $PSScriptRoot
try {
New-Item -ItemType Directory -Force tls,download,../app/src/debug/res/raw,../app/src/debug/res/values,../app/src/debug/res/xml | Out-Null
if (!(Test-Path tls/lan.key)) {
    & $OpenSSL genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:2048 -out tls/lan.key 2> $null
    if ($LASTEXITCODE) { throw '生成密钥失败' }
}
& $OpenSSL req -new -x509 -key tls/lan.key -days 365 -sha256 -subj '/CN=TrainLog Mobile' -addext "subjectAltName=IP:$ip" -addext 'basicConstraints=critical,CA:FALSE' -addext 'extendedKeyUsage=serverAuth' -out tls/lan.crt
if ($LASTEXITCODE) { throw '生成局域网证书失败' }
Copy-Item tls/lan.crt ../app/src/debug/res/raw/lan_cert.crt -Force
"TRAINLOG_LAN_IP=$ip" | Set-Content -Encoding ascii .env
"<resources><string name=""server"">https://$($ip):8443</string></resources>" | Set-Content -Encoding ascii ../app/src/debug/res/values/server.xml
"<network-security-config><domain-config cleartextTrafficPermitted=""false""><domain includeSubdomains=""false"">$ip</domain><trust-anchors><certificates src=""@raw/lan_cert""/></trust-anchors></domain-config></network-security-config>" | Set-Content -Encoding ascii ../app/src/debug/res/xml/network.xml
} finally { Pop-Location }
