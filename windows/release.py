import pathlib,struct,sys
from cryptography.hazmat.primitives.asymmetric import rsa,padding
from cryptography.hazmat.primitives import serialization,hashes
from base64 import b64encode
p=pathlib.Path("release.pem")
if not p.exists():
 key=rsa.generate_private_key(public_exponent=65537,key_size=3072)
 p.write_bytes(key.private_bytes(serialization.Encoding.PEM,serialization.PrivateFormat.PKCS8,serialization.NoEncryption()))
key=serialization.load_pem_private_key(p.read_bytes(),None)
pub=key.public_key().public_numbers()
pathlib.Path("modulus").write_text(b64encode(pub.n.to_bytes(384,'big')).decode())
if len(sys.argv)>1:
 data=struct.pack('<i',int(sys.argv[1]))+pathlib.Path("ApplicationManager.exe").read_bytes()
 pathlib.Path("Windows.amupdate").write_bytes(key.sign(data,padding.PKCS1v15(),hashes.SHA256())+data)
