import unicodedata

GOVERNORATES = [
    "Ariana",
    "Béja",
    "Ben Arous",
    "Bizerte",
    "Gabès",
    "Gafsa",
    "Jendouba",
    "Kairouan",
    "Kasserine",
    "Kébili",
    "Le Kef",
    "Mahdia",
    "La Manouba",
    "Médenine",
    "Monastir",
    "Nabeul",
    "Sfax",
    "Sidi Bouzid",
    "Siliana",
    "Sousse",
    "Tataouine",
    "Tozeur",
    "Tunis",
    "Zaghouan",
]

UNKNOWN = "Unknown"


def slug(name: str) -> str:
    """'Sidi Bouzid' -> 'sidi-bouzid', 'Béja' -> 'beja'."""
    ascii_name = unicodedata.normalize("NFKD", name).encode("ascii", "ignore").decode()
    return "-".join(ascii_name.lower().replace("-", " ").split())


_BY_SLUG = {slug(name): name for name in GOVERNORATES}
_BY_SLUG |= {"kef": "Le Kef", "manouba": "La Manouba"}


def find(value: str) -> str | None:
    return _BY_SLUG.get(slug(value))
