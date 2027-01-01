# FoodRescue TN front end

Angular application. It logs in with Keycloak and calls only the API Gateway.

## Run

`docker compose up -d --build --wait` in `Backend` also starts it: http://localhost:4200

To develop it (Node 24), stop that container and use the Angular server:

```powershell
cd Backend
docker compose stop frontend
cd ..\Frontend
npm ci
npm start
```

## Folders

One folder per microservice, with its pages and the class that calls its API:

| Folder | Service | Pages |
| --- | --- | --- |
| `donation` | Donation Offer | Offers |
| `matching` | Matching & Pickup | Matches, Pickups, map of the drivers |
| `partner` | Partner Registry | Partners |
| `volunteer` | Volunteer Driver | My driver profile, Drivers |
| `surprise` | Surprise Basket | Baskets, Orders |
| `user` | User & Notification | Profile and notifications, Users |
| `impact` | Impact Analytics | Dashboard, reports, forecast |
| `core` | – | login, HTTP calls, messages |

- `core/auth.ts`: Keycloak login (authorization code with PKCE), roles, token renewal.
- `core/http.ts`: adds the Gateway address and the token to every call, and shows the errors.
- The menu hides the pages of the other roles. The real protection is in the Gateway (401) and the services (403).

## Demonstration

Use a private window for each account, or log out between two steps. Password: `demo`.

1. `admin`, **Partners**: verify *Association Baraka*.
2. `driver`, **My driver profile**: create the profile, add a vehicle, save the availability, send the position. Then `admin`, **Drivers**: verify the driver.
3. `donor`, **Offers**: publish 40 kg of bread for *Boulangerie El Medina*.
4. `association`, **Offers**: ask for 10 kg. **Matches**: plan the pickup. **Pickups**: choose the driver on the map.
5. `driver`, **Pickups**: *Food picked up*, then *Delivered*.
6. `donor`, **Baskets**: sell baskets from the food left.
7. `citizen`, **Baskets**: order. **Orders**: pay, and read the code.
8. `donor`, **Orders**: enter the code.
9. `admin`, **Impact**: the kilograms went up.

To receive notifications, `association` saves its **Profile**, then `admin` links it to its partner in **Users**.
