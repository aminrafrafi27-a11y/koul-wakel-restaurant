// Recette de bout en bout de l'API REST, de la sécurité, du site public, de l'espace de gestion et de l'espace livreur (Sprints 2 à 7).
// Usage : node api-smoke-test.mjs [imagePath]   (application démarrée sur http://localhost:8080)
import { readFileSync } from 'node:fs';

const ROOT = 'http://localhost:8080';
const BASE = ROOT + '/api';
let passed = 0, failed = 0;
const failures = [];

// Comptes de démonstration (voir DataInitializer). Les appels se font en HTTP Basic, en ADMIN par défaut ;
// passer un autre compte [identifiant, mot de passe] en dernier argument, ou null pour un appel anonyme.
const ADMIN = ['admin', 'admin123'];
const STAFF = ['staff', 'staff123'];
const COURIER = ['livreur', 'livreur123'];
const CLIENT = ['client', 'client123'];
const ANONYMOUS = null;
const basic = ([user, password]) => 'Basic ' + Buffer.from(`${user}:${password}`).toString('base64');

async function call(method, path, body, headers = {}, as = ADMIN) {
  const opts = { method, headers: { ...headers } };
  if (as) opts.headers.Authorization = basic(as);
  if (body !== undefined && !(body instanceof FormData)) {
    opts.headers['Content-Type'] = 'application/json';
    opts.body = typeof body === 'string' ? body : JSON.stringify(body);
  } else if (body instanceof FormData) {
    opts.body = body;
  }
  const res = await fetch(BASE + path, opts);
  const text = await res.text();
  let json = null;
  try { json = text ? JSON.parse(text) : null; } catch { json = text; }
  return { status: res.status, body: json, headers: res.headers };
}

function check(label, condition, detail = '') {
  if (condition) { passed++; console.log(`  OK   ${label}`); }
  else { failed++; failures.push(label); console.log(`  FAIL ${label} ${detail}`); }
}

async function expect(label, method, path, body, expectedStatus, as = ADMIN) {
  const r = await call(method, path, body, {}, as);
  check(`${label} -> ${expectedStatus}`, r.status === expectedStatus,
    `(reçu ${r.status} : ${JSON.stringify(r.body)?.slice(0, 250)})`);
  return r.body;
}

const pad = n => String(n).padStart(2, '0');
const localDate = d => `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`;
const tomorrow = localDate(new Date(Date.now() + 86400000));
const yesterday = localDate(new Date(Date.now() - 86400000));
const stockOf = async id => Number((await call('GET', `/ingredients/${id}`)).body.quantityInStock);
const uid = Date.now().toString().slice(-6);

// ---------------------------------------------------------------- 1. Carte
console.log('\n== Catégories');
const cats = await expect('Lister', 'GET', '/categories', undefined, 200);
check('6 catégories avec dishCount', cats.length >= 6 && cats[0].dishCount > 0);
await expect('Validation nom vide', 'POST', '/categories', { name: '' }, 400);
const cat = await expect('Créer', 'POST', '/categories', { name: `Salades ${uid}`, description: 'Test', displayOrder: 9 }, 201);
await expect('Doublon (casse ignorée)', 'POST', '/categories', { name: `SALADES ${uid}` }, 409);
await expect('Modifier', 'PUT', `/categories/${cat.id}`, { name: `Salades fraîches ${uid}`, displayOrder: 7 }, 200);
await expect('Consulter', 'GET', `/categories/${cat.id}`, undefined, 200);
await expect('Supprimer une catégorie qui a des plats', 'DELETE', '/categories/1', undefined, 409);
await expect('Introuvable', 'GET', '/categories/99999', undefined, 404);

console.log('\n== Plats');
const pizzas = await expect('Recherche "pizza"', 'GET', '/dishes?q=pizza', undefined, 200);
check('au moins 2 pizzas', pizzas.totalElements >= 2);
const cheap = await expect('Catégorie 3 et prix <= 25', 'GET', '/dishes?categoryId=3&maxPrice=25&sort=price,asc', undefined, 200);
check('filtre prix respecté', cheap.content.every(d => d.price <= 25 && d.categoryId === 3));
await expect('Tri inconnu', 'GET', '/dishes?sort=inconnu', undefined, 400);
await expect('Prix invalide', 'POST', '/dishes', { name: 'X', price: -2, available: true, preparationTime: 10, categoryId: cat.id }, 400);
const dish = await expect('Créer', 'POST', '/dishes',
  { name: `Salade niçoise ${uid}`, description: 'Thon, œuf, olives', price: 19.5, available: true, featured: false, preparationTime: 12, categoryId: cat.id }, 201);
await expect('Doublon', 'POST', '/dishes', { name: `salade niçoise ${uid}`, price: 10, available: true, preparationTime: 5, categoryId: cat.id }, 409);
await expect('Modifier', 'PUT', `/dishes/${dish.id}`,
  { name: `Salade niçoise ${uid}`, price: 21, available: true, preparationTime: 12, categoryId: cat.id }, 200);
const unav = await expect('Indisponible', 'PATCH', `/dishes/${dish.id}/availability?available=false`, undefined, 200);
check('available=false', unav.available === false);
await expect('Disponible', 'PATCH', `/dishes/${dish.id}/availability?available=true`, undefined, 200);
const recipe = await expect('Définir la recette', 'PUT', `/dishes/${dish.id}/ingredients`,
  [{ ingredientId: 12, quantity: 0.15 }, { ingredientId: 16, quantity: 1 }], 200);
check('recette de 2 lignes', recipe.length === 2);
await expect('Recette : ingrédient en double', 'PUT', `/dishes/${dish.id}/ingredients`,
  [{ ingredientId: 12, quantity: 0.1 }, { ingredientId: 12, quantity: 0.2 }], 409);
const recipe2 = await expect('Recette : remplacement', 'PUT', `/dishes/${dish.id}/ingredients`, [{ ingredientId: 12, quantity: 0.2 }], 200);
check('recette remplacée (1 ligne, 0.2)', recipe2.length === 1 && Number(recipe2[0].quantity) === 0.2);
if (process.argv[2]) {
  const form = new FormData();
  form.append('file', new Blob([readFileSync(process.argv[2])], { type: 'image/jpeg' }), 'photo.jpg');
  const up = await call('POST', `/dishes/${dish.id}/image`, form);
  check('Téléverser une image -> 200', up.status === 200 && up.body.imageUrl.startsWith('/uploads/dishes/'), JSON.stringify(up.body));
  const img = await fetch('http://localhost:8080' + up.body.imageUrl);
  check('Image servie sous /uploads -> 200', img.status === 200);
  const bad = new FormData();
  bad.append('file', new Blob(['texte'], { type: 'text/plain' }), 'note.txt');
  const badUp = await call('POST', `/dishes/${dish.id}/image`, bad);
  check('Fichier non image -> 409', badUp.status === 409);
}
await expect('Supprimer un plat déjà commandé', 'DELETE', '/dishes/1', undefined, 409);
await expect('Supprimer', 'DELETE', `/dishes/${dish.id}`, undefined, 204);
await expect('Plat supprimé', 'GET', `/dishes/${dish.id}`, undefined, 404);
await expect('Supprimer une catégorie vide', 'DELETE', `/categories/${cat.id}`, undefined, 204);

// ---------------------------------------------------------------- 2. Tables & réservations
console.log('\n== Tables');
const tables = await expect('Lister', 'GET', '/tables', undefined, 200);
check('12 tables', tables.length >= 12);
const tnum = 100 + Number(uid.slice(-2));
const table = await expect('Créer', 'POST', '/tables', { number: tnum, capacity: 4, location: 'Mezzanine' }, 201);
await expect('Doublon de numéro', 'POST', '/tables', { number: tnum, capacity: 2, location: 'Salle' }, 409);
await expect('Capacité invalide', 'POST', '/tables', { number: 999, capacity: 0, location: 'Salle' }, 400);
await expect('Modifier', 'PUT', `/tables/${table.id}`, { number: tnum, capacity: 6, location: 'Mezzanine' }, 200);
await expect('Hors service', 'PATCH', `/tables/${table.id}/status?status=HORS_SERVICE`, undefined, 200);
await expect('Supprimer', 'DELETE', `/tables/${table.id}`, undefined, 204);
await expect('Supprimer une table avec historique', 'DELETE', '/tables/1', undefined, 409);
const avail = await expect('Disponibles demain 20:00 pour 4', 'GET', `/tables/available?date=${tomorrow}&time=20:00&partySize=4`, undefined, 200);
check('tables disponibles >= 4 places, pas hors service', avail.length > 0 && avail.every(t => t.capacity >= 4 && t.status !== 'HORS_SERVICE'));
await expect('partySize hors bornes', 'GET', `/tables/available?date=${tomorrow}&time=20:00&partySize=50`, undefined, 400);

console.log('\n== Réservations');
const person = { firstName: 'Test', lastName: `Client${uid}`, phone: '+216 20 000 000', email: `test${uid}@example.com` };
const res1 = await expect('Créer (table auto)', 'POST', '/reservations', { ...person, date: tomorrow, time: '20:00', partySize: 4 }, 201);
check('table attribuée et EN_ATTENTE', res1.tableId && res1.status === 'EN_ATTENTE' && res1.reference.startsWith('RES-'));
await expect('Même table, créneau qui chevauche', 'POST', '/reservations',
  { ...person, date: tomorrow, time: '21:00', partySize: 2, tableId: res1.tableId }, 409);
const res2 = await expect('Même table, 2 h plus tard', 'POST', '/reservations',
  { ...person, date: tomorrow, time: '22:00', partySize: 2, tableId: res1.tableId }, 201);
await expect('Hors horaires (23:30)', 'POST', '/reservations', { ...person, date: tomorrow, time: '23:30', partySize: 2 }, 409);
await expect('Date passée', 'POST', '/reservations', { ...person, date: yesterday, time: '20:00', partySize: 2 }, 400);
await expect('Table trop petite', 'POST', '/reservations', { ...person, date: tomorrow, time: '13:00', partySize: 6, tableId: 1 }, 409);
const search = await expect('Recherche par statut + texte', 'GET', `/reservations?status=EN_ATTENTE&q=Client${uid}`, undefined, 200);
check('2 réservations trouvées', search.totalElements === 2);
await expect('Par référence', 'GET', `/reservations/reference/${res1.reference}`, undefined, 200);
const conf = await expect('Confirmer', 'PATCH', `/reservations/${res1.id}/confirm`, undefined, 200);
check('CONFIRMEE', conf.status === 'CONFIRMEE');
await expect('Confirmer deux fois', 'PATCH', `/reservations/${res1.id}/confirm`, undefined, 409);
await expect('Modifier (5 personnes)', 'PUT', `/reservations/${res1.id}`, { ...person, date: tomorrow, time: '20:00', partySize: 5 }, 200);
await expect('Annulation client : mauvais email', 'POST', `/reservations/reference/${res2.reference}/cancel?email=autre@example.com`, undefined, 409);
const canc = await expect('Annulation client', 'POST', `/reservations/reference/${res2.reference}/cancel?email=${person.email}`, undefined, 200);
check('ANNULEE', canc.status === 'ANNULEE');
await expect('Terminer une réservation annulée', 'PATCH', `/reservations/${res2.id}/complete`, undefined, 409);
const done = await expect('Terminer', 'PATCH', `/reservations/${res1.id}/complete`, undefined, 200);
check('TERMINEE', done.status === 'TERMINEE');
await expect('Supprimer', 'DELETE', `/reservations/${res2.id}`, undefined, 204);

// ---------------------------------------------------------------- 3. Clients & commandes
console.log('\n== Clients');
const cust = await expect('Créer', 'POST', '/customers', { firstName: 'Amel', lastName: `Test${uid}`, email: `amel${uid}@example.com`, phone: '+216 21 111 222' }, 201);
await expect('Email en double', 'POST', '/customers', { firstName: 'A', lastName: 'B', email: `AMEL${uid}@example.com`, phone: '+216 21 111 223' }, 409);
await expect('Téléphone invalide', 'POST', '/customers', { firstName: 'A', lastName: 'B', phone: 'abc' }, 400);
const cs = await expect('Recherche', 'GET', `/customers?q=Test${uid}`, undefined, 200);
check('client trouvé (nom ou email)', cs.content.some(c => c.id === cust.id));
await expect('Modifier', 'PUT', `/customers/${cust.id}`, { firstName: 'Amel', lastName: `Test${uid}`, email: `amel${uid}@example.com`, phone: '+216 21 111 222', address: '1 rue Test' }, 200);
await expect('Supprimer un client avec commandes', 'DELETE', '/customers/1', undefined, 409);

console.log('\n== Commandes : sur place + stock');
const dineTable = (await call('GET', '/tables?status=DISPONIBLE')).body[0]; // table libre (les données de démo varient chaque jour)
// Margherita (id 12) : Farine(1) 0.2, Tomates(2) 0.1, Mozzarella(3) 0.15, Basilic(4) 0.005, Huile(23) 0.01
const flourBefore = await stockOf(1), mozzaBefore = await stockOf(3);
const o1 = await expect('Créer SUR_PLACE (table libre)', 'POST', '/orders',
  { type: 'SUR_PLACE', customerId: cust.id, tableId: dineTable.id, items: [{ dishId: 12, quantity: 2 }, { dishId: 23, quantity: 1 }, { dishId: 12, quantity: 1 }], notes: 'Test' }, 201);
check('EN_ATTENTE, 2 lignes (quantités fusionnées), total = 3x24 + 9 = 81', o1.status === 'EN_ATTENTE' && o1.items.length === 2 && Number(o1.totalAmount) === 81,
  JSON.stringify({ s: o1.status, n: o1.items.length, t: o1.totalAmount }));
check('paiement sur place, prochains statuts CONFIRMEE/ANNULEE', o1.paymentMethod === 'SUR_PLACE' && o1.nextStatuses.includes('CONFIRMEE'));
check('table occupée', (await call('GET', `/tables/${dineTable.id}`)).body.status === 'OCCUPEE');
check('stock inchangé tant que non confirmée', await stockOf(1) === flourBefore);
await expect('Transition interdite EN_ATTENTE -> LIVREE', 'PATCH', `/orders/${o1.id}/status`, { status: 'LIVREE' }, 409);
await expect('Statut inconnu', 'PATCH', `/orders/${o1.id}/status`, { status: 'PERDUE' }, 400);
const upd = await expect('Modifier en attente (1 pizza)', 'PUT', `/orders/${o1.id}`,
  { type: 'SUR_PLACE', customerId: cust.id, tableId: dineTable.id, items: [{ dishId: 12, quantity: 3 }] }, 200);
check('total recalculé = 72', Number(upd.totalAmount) === 72);
const c1 = await expect('Confirmer', 'PATCH', `/orders/${o1.id}/status`, { status: 'CONFIRMEE' }, 200);
check('stockDeducted = true', c1.stockDeducted === true);
const flourAfter = await stockOf(1), mozzaAfter = await stockOf(3);
check('Farine -0.6 kg (3 x 0.2)', Math.abs(flourBefore - flourAfter - 0.6) < 1e-6, `${flourBefore} -> ${flourAfter}`);
check('Mozzarella -0.45 kg', Math.abs(mozzaBefore - mozzaAfter - 0.45) < 1e-6, `${mozzaBefore} -> ${mozzaAfter}`);
await expect('Modifier après confirmation', 'PUT', `/orders/${o1.id}`, { type: 'SUR_PLACE', customerId: cust.id, tableId: dineTable.id, items: [{ dishId: 12, quantity: 1 }] }, 409);
await expect('En préparation', 'PATCH', `/orders/${o1.id}/status`, { status: 'EN_PREPARATION' }, 200);
await expect('Prête', 'PATCH', `/orders/${o1.id}/status`, { status: 'PRETE' }, 200);
await expect('Sur place : EN_LIVRAISON interdit', 'PATCH', `/orders/${o1.id}/status`, { status: 'EN_LIVRAISON' }, 409);
const served = await expect('Servie', 'PATCH', `/orders/${o1.id}/status`, { status: 'LIVREE' }, 200);
check('payée', served.paid === true);
check('pas de double déduction après plusieurs changements de statut', await stockOf(1) === flourAfter);
check('table libérée', (await call('GET', `/tables/${dineTable.id}`)).body.status === 'DISPONIBLE');
await expect('Supprimer une commande livrée', 'DELETE', `/orders/${o1.id}`, undefined, 409);

console.log('\n== Commandes : annulation et réintégration du stock');
const o2 = await expect('Créer À EMPORTER (nouveau client)', 'POST', '/orders',
  { type: 'A_EMPORTER', customer: { firstName: 'Nizar', lastName: `Test${uid}`, phone: '+216 22 333 444' }, items: [{ dishId: 12, quantity: 1 }] }, 201);
await expect('Confirmer', 'PATCH', `/orders/${o2.id}/status`, { status: 'CONFIRMEE' }, 200);
const flourMid = await stockOf(1);
const cancelled = await expect('Annuler', 'PATCH', `/orders/${o2.id}/status`, { status: 'ANNULEE' }, 200);
check('stock réintégré (+0.2 kg farine)', Math.abs(await stockOf(1) - flourMid - 0.2) < 1e-6 && cancelled.stockDeducted === false);
await expect('Supprimer une commande annulée', 'DELETE', `/orders/${o2.id}`, undefined, 204);
await expect('Plat indisponible (Donuts, id 22)', 'POST', '/orders', { type: 'A_EMPORTER', customerId: cust.id, items: [{ dishId: 22, quantity: 1 }] }, 409);
await expect('Sur place sans table', 'POST', '/orders', { type: 'SUR_PLACE', customerId: cust.id, items: [{ dishId: 12, quantity: 1 }] }, 409);
await expect('Sans client', 'POST', '/orders', { type: 'A_EMPORTER', items: [{ dishId: 12, quantity: 1 }] }, 409);
await expect('Sans plat', 'POST', '/orders', { type: 'A_EMPORTER', customerId: cust.id, items: [] }, 400);
await expect('JSON mal formé', 'POST', '/orders', '{"type": ', 400);
await expect('Id non numérique', 'GET', '/orders/abc', undefined, 400);
const active = await expect('Commandes en cours', 'GET', '/orders/active', undefined, 200);
check('aucune commande terminée dans les commandes en cours', active.every(o => !['LIVREE', 'ANNULEE'].includes(o.status)));
const filtered = await expect('Recherche LIVREE + LIVRAISON', 'GET', '/orders?status=LIVREE&type=LIVRAISON&size=5', undefined, 200);
check('filtres respectés', filtered.content.length > 0 && filtered.content.every(o => o.status === 'LIVREE' && o.type === 'LIVRAISON'));

// ---------------------------------------------------------------- 4. Livraisons & livreurs
console.log('\n== Livreurs');
const dps = await expect('Lister', 'GET', '/delivery-persons', undefined, 200);
check('4 livreurs', dps.length >= 4);
const dp = await expect('Créer', 'POST', '/delivery-persons', { firstName: 'Ali', lastName: `Test${uid}`, phone: '+216 50 000 111', email: `ali${uid}@koulwakel.tn`, available: true }, 201);
await expect('Email en double', 'POST', '/delivery-persons', { firstName: 'B', lastName: 'C', phone: '+216 50 000 112', email: `ALI${uid}@koulwakel.tn`, available: true }, 409);
await expect('Modifier', 'PUT', `/delivery-persons/${dp.id}`, { firstName: 'Ali', lastName: `Test${uid}`, phone: '+216 50 000 999', email: `ali${uid}@koulwakel.tn`, available: true, status: 'ACTIF' }, 200);
const avDp = await expect('Disponibles', 'GET', '/delivery-persons/available', undefined, 200);
check('uniquement actifs et disponibles', avDp.every(p => p.available && p.status === 'ACTIF'));
await expect('Historique de Sami', 'GET', '/delivery-persons/1/deliveries?size=5', undefined, 200);
await expect('Supprimer un livreur avec historique', 'DELETE', '/delivery-persons/1', undefined, 409);

console.log('\n== Livraison complète');
await expect('Créer LIVRAISON sans adresse', 'POST', '/orders', { type: 'LIVRAISON', customerId: cust.id, items: [{ dishId: 17, quantity: 1 }] }, 409);
const o4 = await expect('Créer LIVRAISON', 'POST', '/orders',
  { type: 'LIVRAISON', customerId: cust.id, items: [{ dishId: 17, quantity: 2 }], delivery: { address: '1 rue Test, Tunis', contactPhone: '+216 21 111 222', instructions: '3e étage' } }, 201);
check('frais de livraison inclus : 2 x 32 + 5 = 69', Number(o4.totalAmount) === 69 && o4.delivery.status === 'EN_ATTENTE' && o4.paymentMethod === 'A_LA_LIVRAISON');
await expect('Paiement incompatible', 'POST', '/orders',
  { type: 'LIVRAISON', customerId: cust.id, paymentMethod: 'SUR_PLACE', items: [{ dishId: 17, quantity: 1 }], delivery: { address: 'x', contactPhone: '+216 21 111 222' } }, 409);
const dId = o4.delivery.id;
await expect('Affecter avant confirmation', 'PUT', `/deliveries/${dId}/assign`, { deliveryPersonId: dp.id }, 409);
await expect('Confirmer la commande', 'PATCH', `/orders/${o4.id}/status`, { status: 'CONFIRMEE' }, 200);
await expect('Affecter un livreur indisponible (Fares)', 'PUT', `/deliveries/${dId}/assign`, { deliveryPersonId: 3 }, 409);
await expect('Affecter un livreur en congé (Rim)', 'PUT', `/deliveries/${dId}/assign`, { deliveryPersonId: 4 }, 409);
const asg = await expect('Affecter', 'PUT', `/deliveries/${dId}/assign`, { deliveryPersonId: dp.id }, 200);
check('ASSIGNEE', asg.status === 'ASSIGNEE' && asg.deliveryPersonId === dp.id);
check('livreur devenu indisponible', (await call('GET', `/delivery-persons/${dp.id}`)).body.available === false);
await expect('Départ avant que la commande soit prête', 'PATCH', `/deliveries/${dId}/start`, undefined, 409);
await expect('En préparation', 'PATCH', `/orders/${o4.id}/status`, { status: 'EN_PREPARATION' }, 200);
await expect('Prête', 'PATCH', `/orders/${o4.id}/status`, { status: 'PRETE' }, 200);
await expect('Livraison : LIVREE directement interdit', 'PATCH', `/orders/${o4.id}/status`, { status: 'LIVREE' }, 409);
const st = await expect('Départ', 'PATCH', `/deliveries/${dId}/start`, undefined, 200);
check('EN_COURS / commande EN_LIVRAISON', st.status === 'EN_COURS' && st.orderStatus === 'EN_LIVRAISON');
await expect('Changer le statut du livreur pendant la course', 'PUT', `/delivery-persons/${dp.id}`,
  { firstName: 'Ali', lastName: `Test${uid}`, phone: '+216 50 000 999', email: `ali${uid}@koulwakel.tn`, available: false, status: 'EN_CONGE' }, 409);
const comp = await expect('Livrée', 'PATCH', `/deliveries/${dId}/complete`, undefined, 200);
check('LIVREE, deliveredAt, commande LIVREE', comp.status === 'LIVREE' && comp.deliveredAt && comp.orderStatus === 'LIVREE');
check('livreur de nouveau disponible', (await call('GET', `/delivery-persons/${dp.id}`)).body.available === true);
await expect('Modifier l\'adresse après livraison', 'PUT', `/deliveries/${dId}`, { address: 'y', contactPhone: '+216 21 111 222' }, 409);

console.log('\n== Livraison échouée');
const o5 = await expect('Créer LIVRAISON', 'POST', '/orders',
  { type: 'LIVRAISON', customerId: cust.id, items: [{ dishId: 23, quantity: 1 }], delivery: { address: '2 rue Test', contactPhone: '+216 21 111 222' } }, 201);
await expect('Confirmer', 'PATCH', `/orders/${o5.id}/status`, { status: 'CONFIRMEE' }, 200);
await expect('Affecter', 'PUT', `/deliveries/${o5.delivery.id}/assign`, { deliveryPersonId: dp.id }, 200);
const fl = await expect('Échec', 'PATCH', `/deliveries/${o5.delivery.id}/fail?reason=Client absent`, undefined, 200);
check('ECHOUEE + commande ANNULEE', fl.status === 'ECHOUEE' && fl.orderStatus === 'ANNULEE');
const o5after = (await call('GET', `/orders/${o5.id}`)).body;
check('stock non réintégré (plats préparés)', o5after.stockDeducted === true && o5after.notes.includes('Client absent'));
const deliveries = await expect('Liste filtrée par livreur', 'GET', `/deliveries?deliveryPersonId=${dp.id}`, undefined, 200);
check('2 livraisons pour le nouveau livreur', deliveries.totalElements === 2);

// ---------------------------------------------------------------- 5. Stock
console.log('\n== Ingrédients & mouvements');
const low = await expect('Stock faible', 'GET', '/ingredients/low-stock', undefined, 200);
check('alertes présentes et cohérentes', low.length >= 1 && low.every(i => i.lowStock && Number(i.quantityInStock) <= Number(i.minimumThreshold)));
const ing = await expect('Créer avec stock initial', 'POST', '/ingredients',
  { name: `Safran ${uid}`, unit: 'G', minimumThreshold: 10, unitPrice: 12.5, supplier: 'Épices du Sud', initialQuantity: 50 }, 201);
check('quantité initiale 50', Number(ing.quantityInStock) === 50);
await expect('Doublon', 'POST', '/ingredients', { name: `safran ${uid}`, unit: 'G', minimumThreshold: 1, unitPrice: 1 }, 409);
await expect('Unité inconnue', 'POST', '/ingredients', { name: 'X', unit: 'TONNE', minimumThreshold: 1, unitPrice: 1 }, 400);
await expect('Modifier (seuil 60)', 'PUT', `/ingredients/${ing.id}`, { name: `Safran ${uid}`, unit: 'G', minimumThreshold: 60, unitPrice: 12.5 }, 200);
check('devenu stock faible (50 <= 60)', (await call('GET', `/ingredients/${ing.id}`)).body.lowStock === true);
await expect('Entrée de stock', 'POST', '/stock-movements', { ingredientId: ing.id, type: 'ENTREE', quantity: 30, reason: 'Livraison' }, 201);
await expect('Sortie supérieure au stock', 'POST', '/stock-movements', { ingredientId: ing.id, type: 'SORTIE', quantity: 500 }, 409);
await expect('Sortie', 'POST', '/stock-movements', { ingredientId: ing.id, type: 'SORTIE', quantity: 5, reason: 'Perte' }, 201);
check('stock = 50 + 30 - 5 = 75', await stockOf(ing.id) === 75);
const mv = await expect('Historique de l\'ingrédient', 'GET', `/stock-movements?ingredientId=${ing.id}`, undefined, 200);
check('3 mouvements', mv.totalElements === 3);
const mvOrder = await expect('Sorties du jour', 'GET', `/stock-movements?type=SORTIE&from=${localDate(new Date())}`, undefined, 200);
check('sorties liées aux commandes du jour', mvOrder.content.some(m => m.orderNumber));
await expect('Supprimer un ingrédient utilisé dans une recette', 'DELETE', '/ingredients/1', undefined, 409);
await expect('Supprimer', 'DELETE', `/ingredients/${ing.id}`, undefined, 204);
await expect('Supprimer le livreur sans historique… (il en a 2)', 'DELETE', `/delivery-persons/${dp.id}`, undefined, 409);

// ---------------------------------------------------------------- 6. Statistiques & requêtes avancées
console.log('\n== Requêtes avancées (carte, planning)');
const byCat = await expect('Plats de la catégorie 3 entre 10 et 25', 'GET', '/dishes/category/3?minPrice=10&maxPrice=25', undefined, 200);
check('catégorie + fourchette + tri prix croissant', byCat.length >= 1
  && byCat.every(d => d.categoryId === 3 && d.price >= 10 && d.price <= 25)
  && byCat.every((d, i) => i === 0 || byCat[i - 1].price <= d.price));
const byCatAvail = await expect('Version JPQL (disponibles uniquement)', 'GET', '/dishes/category/3?availableOnly=true', undefined, 200);
check('uniquement des plats disponibles', byCatAvail.length >= 1 && byCatAvail.every(d => d.available));
await expect('Fourchette inversée', 'GET', '/dishes/category/3?minPrice=30&maxPrice=10', undefined, 400);
await expect('Catégorie inconnue', 'GET', '/dishes/category/99999', undefined, 404);
const agenda = await expect('Planning 7 jours', 'GET', '/reservations/agenda', undefined, 200);
check('planning trié par date puis heure', agenda.every((r, i) => i === 0
  || (agenda[i - 1].date + agenda[i - 1].time) <= (r.date + r.time)));
await expect('Planning à l\'envers', 'GET', `/reservations/agenda?from=${tomorrow}&to=${yesterday}`, undefined, 400);

console.log('\n== Statistiques : cohérence des agrégations');
const near = (a, b) => Math.abs(Number(a) - Number(b)) < 0.006;
const sum = (arr, k) => arr.reduce((t, x) => t + Number(x[k]), 0);
const today = localDate(new Date());
const summary = await expect('Synthèse 30 jours', 'GET', '/statistics/summary', undefined, 200);
const daily = await expect('CA journalier 30 jours', 'GET', '/statistics/sales/daily', undefined, 200);
check('30 points, jours sans vente inclus', daily.length === 30 && daily[29].period === today);
check('somme des jours = CA de la période', near(sum(daily, 'revenue'), summary.revenue));
check('somme des commandes = commandes livrées', sum(daily, 'orderCount') === summary.deliveredOrders);
check('panier moyen = CA / commandes', near(summary.averageBasket,
  Math.round(summary.revenue / summary.deliveredOrders * 100) / 100));
const monthly = await expect('CA mensuel 12 mois', 'GET', '/statistics/sales/monthly', undefined, 200);
const yearly = await expect('CA annuel', 'GET', '/statistics/sales/yearly', undefined, 200);
check('12 mois consécutifs jusqu\'au mois courant', monthly.length === 12 && monthly[11].period === today.slice(0, 7));
const firstYear = monthly[0].period.slice(0, 4);
check('CA des 12 mois <= CA des années couvertes',
  sum(monthly, 'revenue') <= sum(yearly.filter(y => y.period >= firstYear), 'revenue') + 0.006);
const hourly = await expect('Ventes par heure (SQL natif)', 'GET', '/statistics/sales/hourly', undefined, 200);
check('heures 0-23 croissantes, total = commandes livrées', hourly.every((h, i) => h.hour >= 0 && h.hour <= 23
  && (i === 0 || hourly[i - 1].hour < h.hour)) && sum(hourly, 'orderCount') === summary.deliveredOrders);
const byType = await expect('Ventes par type', 'GET', '/statistics/sales/by-type', undefined, 200);
check('types : CA total identique et parts ≈ 100 %', near(sum(byType, 'revenue'), summary.revenue)
  && Math.abs(sum(byType, 'sharePercent') - 100) <= 0.5);
const byStatus = await expect('Commandes par statut', 'GET', '/statistics/orders-by-status', undefined, 200);
check('7 statuts, total = commandes de la période', byStatus.length === 7 && sum(byStatus, 'count') === summary.totalOrders
  && byStatus.find(st => st.status === 'ANNULEE').count === summary.cancelledOrders);
const top = await expect('Top 5 des plats', 'GET', '/statistics/top-dishes?limit=5', undefined, 200);
check('5 plats classés par quantité décroissante', top.length === 5 && top.every((d, i) => d.rank === i + 1
  && (i === 0 || top[i - 1].quantitySold >= d.quantitySold)));
const catStats = await expect('Ventes par catégorie', 'GET', '/statistics/categories', undefined, 200);
check('parts des catégories ≈ 100 %', Math.abs(sum(catStats, 'sharePercent') - 100) <= 0.5);
const customers = await expect('Meilleurs clients', 'GET', '/statistics/top-customers?limit=3', undefined, 200);
check('3 clients classés par nombre de commandes', customers.length === 3
  && customers.every((c, i) => i === 0 || customers[i - 1].orderCount >= c.orderCount));
const couriers = await expect('Activité des livreurs', 'GET', '/statistics/couriers', undefined, 200);
check('livrées + échouées <= livraisons, taux entre 0 et 100', couriers.length >= 1 && couriers.every(c =>
  c.delivered + c.failed <= c.deliveries
  && (c.successRatePercent === null || (c.successRatePercent >= 0 && c.successRatePercent <= 100))));
const consumption = await expect('Consommation des ingrédients', 'GET', '/statistics/ingredient-consumption?limit=5', undefined, 200);
check('triée par coût décroissant', consumption.length >= 1
  && consumption.every((c, i) => i === 0 || Number(consumption[i - 1].cost) >= Number(c.cost)));
await expect('Période inversée', 'GET', `/statistics/summary?from=${tomorrow}&to=${yesterday}`, undefined, 400);
await expect('Date invalide', 'GET', '/statistics/summary?from=2026-13-45', undefined, 400);
await expect('Limite hors bornes', 'GET', '/statistics/top-dishes?limit=500', undefined, 400);
const longRange = await expect('Période longue (2 ans)', 'GET', `/statistics/summary?from=${Number(today.slice(0, 4)) - 1}-01-01&to=${today}`, undefined, 200);
check('CA sur 2 ans >= CA sur 30 jours', Number(longRange.revenue) >= Number(summary.revenue));

console.log('\n== Statistiques : prise en compte d\'une vente en direct');
// Réassort préalable de la recette du tiramisu (id 19) pour ne pas dépendre du niveau de stock
for (const line of (await call('GET', '/dishes/19/ingredients')).body) {
  await call('POST', '/stock-movements', { ingredientId: line.ingredientId, type: 'ENTREE', quantity: Number(line.quantity) * 3, reason: 'Réassort test statistiques' });
}
const dayRange = `from=${today}&to=${today}`;
const qtyOf = (list, id) => (list.find(d => d.dishId === id) || { quantitySold: 0 }).quantitySold;
const before = (await call('GET', `/statistics/summary?${dayRange}`)).body;
const topBefore = (await call('GET', `/statistics/top-dishes?${dayRange}&limit=50`)).body;
const dashBefore = (await call('GET', '/statistics/dashboard')).body;
const sale = await expect('Commande à emporter (3 tiramisus)', 'POST', '/orders',
  { type: 'A_EMPORTER', customerId: cust.id, items: [{ dishId: 19, quantity: 3 }] }, 201);
for (const st of ['CONFIRMEE', 'EN_PREPARATION', 'PRETE', 'LIVREE']) {
  await expect(`Passage au statut ${st}`, 'PATCH', `/orders/${sale.id}/status`, { status: st }, 200);
}
const after = (await call('GET', `/statistics/summary?${dayRange}`)).body;
const topAfter = (await call('GET', `/statistics/top-dishes?${dayRange}&limit=50`)).body;
const dashAfter = (await call('GET', '/statistics/dashboard')).body;
check('CA du jour augmenté du montant de la commande', near(after.revenue - before.revenue, sale.totalAmount));
check('commandes livrées du jour +1', after.deliveredOrders === before.deliveredOrders + 1);
check('quantité vendue du tiramisu +3', qtyOf(topAfter, 19) === qtyOf(topBefore, 19) + 3);
check('tableau de bord : CA du jour et du mois à jour', near(dashAfter.todayRevenue - dashBefore.todayRevenue, sale.totalAmount)
  && near(dashAfter.monthRevenue - dashBefore.monthRevenue, sale.totalAmount));
check('tableau de bord : commande parmi les plus récentes', dashAfter.recentOrders.some(o => o.id === sale.id));

// ---------------------------------------------------------------- 7. Sécurité (Sprint 4)
// Session de navigateur simulée : cookie JSESSIONID, formulaire de connexion et jeton CSRF (pas de HTTP Basic).
class Browser {
  constructor() { this.cookies = new Map(); }
  async request(method, path, { form, json, multipart, headers = {} } = {}) {
    // Même en-tête Accept qu'un vrai navigateur : les erreurs des pages sont rendues en HTML (templates error/*.html)
    const opts = { method, redirect: 'manual', headers: { Accept: 'text/html,application/xhtml+xml,*/*;q=0.8', ...headers } };
    if (this.cookies.size) opts.headers.Cookie = [...this.cookies].map(([k, v]) => `${k}=${v}`).join('; ');
    if (form) {
      opts.headers['Content-Type'] = 'application/x-www-form-urlencoded';
      opts.body = new URLSearchParams(form).toString();
    }
    if (json !== undefined) {
      opts.headers['Content-Type'] = 'application/json';
      opts.body = JSON.stringify(json);
    }
    if (multipart) {
      opts.body = multipart; // FormData : fetch ajoute lui-même l'en-tête multipart/form-data avec sa frontière
    }
    const res = await fetch(ROOT + path.replace(ROOT, ''), opts);
    for (const cookie of res.headers.getSetCookie()) {
      const pair = cookie.split(';')[0];
      const name = pair.slice(0, pair.indexOf('=')), value = pair.slice(pair.indexOf('=') + 1);
      if (!value || /Max-Age=0/i.test(cookie)) this.cookies.delete(name); else this.cookies.set(name, value);
    }
    const text = await res.text();
    return { status: res.status, location: res.headers.get('location') || '', text, json: () => JSON.parse(text) };
  }
}
const hiddenCsrf = html => (html.match(/name="_csrf"\s+value="([^"]+)"/) || [])[1];
const metaContent = (html, name) => (html.match(new RegExp(`<meta[^>]*name="${name}"[^>]*content="([^"]+)"`)) || [])[1];
async function webLogin([username, password]) {
  const browser = new Browser();
  const page = await browser.request('GET', '/connexion');
  const response = await browser.request('POST', '/connexion', { form: { username, password, _csrf: hiddenCsrf(page.text) } });
  return { browser, response };
}

console.log('\n== Sécurité : visiteur anonyme');
await expect('Carte publique', 'GET', '/dishes?size=3', undefined, 200, ANONYMOUS);
await expect('Catégories publiques', 'GET', '/categories', undefined, 200, ANONYMOUS);
await expect('Tables disponibles (public)', 'GET', `/tables/available?date=${tomorrow}&time=20:00&partySize=2`, undefined, 200, ANONYMOUS);
const anon = await call('GET', '/orders', undefined, {}, ANONYMOUS);
check('Commandes sans authentification -> 401 JSON', anon.status === 401 && anon.body?.status === 401
  && /Authentification requise/.test(anon.body?.message), JSON.stringify(anon.body));
check('pas d\'en-tête WWW-Authenticate (pas de fenêtre Basic dans le navigateur)', !anon.headers.get('www-authenticate'));
await expect('Recette d\'un plat (réservée au personnel)', 'GET', '/dishes/12/ingredients', undefined, 401, ANONYMOUS);
await expect('Profil', 'GET', '/me', undefined, 401, ANONYMOUS);
await expect('Statistiques', 'GET', '/statistics/summary', undefined, 401, ANONYMOUS);
await expect('Créer une commande', 'POST', '/orders', { type: 'A_EMPORTER', customerId: 1, items: [{ dishId: 12, quantity: 1 }] }, 401, ANONYMOUS);
const bad = await call('GET', '/me', undefined, {}, ['admin', 'mauvais']);
check('Mauvais mot de passe -> 401 « Identifiant ou mot de passe incorrect »', bad.status === 401 && /incorrect/.test(bad.body?.message),
  JSON.stringify(bad.body));
const byEmail = await expect('Connexion avec l\'email au lieu de l\'identifiant', 'GET', '/me', undefined, 200, ['yasmine.trabelsi@example.com', 'client123']);
check('même compte que « client »', byEmail?.username === 'client');

console.log('\n== Sécurité : réservation en ligne et suivi par référence');
const guestBooking = await expect('Réservation publique (anonyme)', 'POST', '/reservations',
  { firstName: 'Invité', lastName: `Web${uid}`, phone: '+216 20 111 222', email: `web${uid}@example.com`, date: tomorrow, time: '12:30', partySize: 2 }, 201, ANONYMOUS);
const refPath = `/reservations/reference/${guestBooking.reference}`;
await expect('Suivi sans email', 'GET', refPath, undefined, 400, ANONYMOUS);
await expect('Suivi avec un autre email', 'GET', `${refPath}?email=autre@example.com`, undefined, 404, ANONYMOUS);
const tracked = await expect('Suivi avec le bon email (casse ignorée)', 'GET', `${refPath}?email=WEB${uid}@example.com`, undefined, 200, ANONYMOUS);
check('bonne réservation', tracked?.id === guestBooking.id);
await expect('Le personnel consulte sans email', 'GET', refPath, undefined, 200, STAFF);
await expect('Annulation par le client (référence + email)', 'POST', `${refPath}/cancel?email=web${uid}@example.com`, undefined, 200, ANONYMOUS);

console.log('\n== Sécurité : rôle STAFF (personnel)');
const staffMe = await expect('Profil', 'GET', '/me', undefined, 200, STAFF);
check('rôle STAFF uniquement', JSON.stringify(staffMe.roles) === '["STAFF"]');
await expect('Commandes', 'GET', '/orders?size=1', undefined, 200, STAFF);
await expect('Stock faible', 'GET', '/ingredients/low-stock', undefined, 200, STAFF);
await expect('Recette d\'un plat', 'GET', '/dishes/12/ingredients', undefined, 200, STAFF);
await expect('Rendre un plat indisponible', 'PATCH', '/dishes/12/availability?available=false', undefined, 200, STAFF);
await expect('… puis de nouveau disponible', 'PATCH', '/dishes/12/availability?available=true', undefined, 200, STAFF);
const staffStats = await call('GET', '/statistics/summary', undefined, {}, STAFF);
check('Statistiques -> 403 JSON « Accès refusé »', staffStats.status === 403 && /Accès refusé/.test(staffStats.body?.message),
  JSON.stringify(staffStats.body));
await expect('Gestion des utilisateurs', 'GET', '/users', undefined, 403, STAFF);
await expect('Créer une catégorie (réservé ADMIN)', 'POST', '/categories', { name: `Interdit ${uid}` }, 403, STAFF);
await expect('Supprimer une catégorie (réservé ADMIN)', 'DELETE', '/categories/1', undefined, 403, STAFF);
await expect('Espace client', 'GET', '/me/orders', undefined, 403, STAFF);
await expect('Espace livreur', 'GET', '/me/deliveries', undefined, 403, STAFF);

console.log('\n== Sécurité : rôle CUSTOMER (client)');
const me = await expect('Profil', 'GET', '/me', undefined, 200, CLIENT);
check('compte rattaché à sa fiche client', me.customerId > 0 && JSON.stringify(me.roles) === '["CUSTOMER"]');
const myOrders = await expect('Mes commandes', 'GET', '/me/orders?size=100', undefined, 200, CLIENT);
const allMine = await expect('(admin) commandes de cette fiche client', 'GET', `/orders?customerId=${me.customerId}&size=100`, undefined, 200);
check('uniquement ses commandes, et toutes ses commandes', myOrders.totalElements > 0 && myOrders.totalElements === allMine.totalElements
  && myOrders.content.every(o => o.customerId === me.customerId));
await expect('Commande d\'un autre client', 'GET', `/me/orders/${o4.id}`, undefined, 404, CLIENT);
await expect('Annuler la commande d\'un autre client', 'PATCH', `/me/orders/${o4.id}/cancel`, undefined, 404, CLIENT);
await expect('Toutes les commandes', 'GET', '/orders', undefined, 403, CLIENT);
await expect('Tableau de bord', 'GET', '/statistics/dashboard', undefined, 403, CLIENT);
await expect('Espace livreur', 'GET', '/me/deliveries', undefined, 403, CLIENT);
await expect('Recette d\'un plat', 'GET', '/dishes/12/ingredients', undefined, 403, CLIENT);
const mo = await expect('Commander à emporter', 'POST', '/me/orders', { type: 'A_EMPORTER', items: [{ dishId: 12, quantity: 1 }], notes: 'Sans basilic' }, 201, CLIENT);
check('commande au nom du client connecté, EN_ATTENTE', mo.customerId === me.customerId && mo.status === 'EN_ATTENTE');
await expect('Consulter sa commande', 'GET', `/me/orders/${mo.id}`, undefined, 200, CLIENT);
const moCancelled = await expect('Annuler sa commande en attente', 'PATCH', `/me/orders/${mo.id}/cancel`, undefined, 200, CLIENT);
check('ANNULEE', moCancelled.status === 'ANNULEE');
await expect('Annuler deux fois', 'PATCH', `/me/orders/${mo.id}/cancel`, undefined, 409, CLIENT);
const mo2 = await expect('Commander en livraison', 'POST', '/me/orders',
  { type: 'LIVRAISON', items: [{ dishId: 23, quantity: 1 }], delivery: { address: '12 rue de Marseille, Tunis', contactPhone: '+216 22 145 678' } }, 201, CLIENT);
await expect('(staff) confirmer', 'PATCH', `/orders/${mo2.id}/status`, { status: 'CONFIRMEE' }, 200, STAFF);
await expect('Annuler une commande déjà confirmée', 'PATCH', `/me/orders/${mo2.id}/cancel`, undefined, 409, CLIENT);
await expect('Changer le statut soi-même', 'PATCH', `/orders/${mo2.id}/status`, { status: 'LIVREE' }, 403, CLIENT);
const mr = await expect('Réserver une table', 'POST', '/me/reservations', { date: tomorrow, time: '19:30', partySize: 2, comment: 'Anniversaire' }, 201, CLIENT);
check('réservation au nom du client, table attribuée', mr.customerId === me.customerId && mr.tableId && mr.status === 'EN_ATTENTE');
const myRes = await expect('Mes réservations', 'GET', '/me/reservations?size=100', undefined, 200, CLIENT);
check('uniquement ses réservations', myRes.content.some(r => r.id === mr.id) && myRes.content.every(r => r.customerId === me.customerId));
await expect('Annuler la réservation d\'un autre', 'PATCH', `/me/reservations/${guestBooking.id}/cancel`, undefined, 404, CLIENT);
const mrCancelled = await expect('Annuler sa réservation', 'PATCH', `/me/reservations/${mr.id}/cancel`, undefined, 200, CLIENT);
check('ANNULEE', mrCancelled.status === 'ANNULEE');

console.log('\n== Sécurité : rôle DELIVERY_PERSON (livreur)');
const sami = await expect('Profil', 'GET', '/me', undefined, 200, COURIER);
check('compte rattaché à sa fiche livreur', sami.deliveryPersonId > 0 && JSON.stringify(sami.roles) === '["DELIVERY_PERSON"]');
const samiDeliveries = await expect('Mes livraisons', 'GET', '/me/deliveries?size=100', undefined, 200, COURIER);
const samiAll = await expect('(admin) livraisons de ce livreur', 'GET', `/deliveries?deliveryPersonId=${sami.deliveryPersonId}&size=100`, undefined, 200);
check('uniquement ses livraisons, et toutes ses livraisons', samiDeliveries.totalElements > 0
  && samiDeliveries.totalElements === samiAll.totalElements
  && samiDeliveries.content.every(d => d.deliveryPersonId === sami.deliveryPersonId));
const samiActive = await expect('Mes livraisons en cours', 'GET', '/me/deliveries?active=true', undefined, 200, COURIER);
check('seulement ASSIGNEE / EN_COURS', samiActive.content.every(d => ['ASSIGNEE', 'EN_COURS'].includes(d.status)));
await expect('Livraison d\'un autre livreur', 'GET', `/me/deliveries/${dId}`, undefined, 404, COURIER);
await expect('Terminer la livraison d\'un autre', 'PATCH', `/me/deliveries/${dId}/complete`, undefined, 404, COURIER);
await expect('Toutes les livraisons', 'GET', '/deliveries', undefined, 403, COURIER);
await expect('Commandes', 'GET', '/orders', undefined, 403, COURIER);
await expect('Espace client', 'GET', '/me/orders', undefined, 403, COURIER);

console.log('\n== Sécurité : comptes utilisateurs (ADMIN)');
const adminMe = await expect('Profil administrateur', 'GET', '/me', undefined, 200);
const admins = await expect('Rechercher les administrateurs', 'GET', '/users?role=ADMIN', undefined, 200);
check('admin trouvé', admins.content.some(u => u.username === 'admin'));
const staffAcc = { username: `equipe${uid}`, email: `equipe${uid}@koulwakel.tn`, fullName: 'Équipe Test', password: 'Service2026', roles: ['STAFF'], enabled: true };
const su = await expect('Créer un compte STAFF', 'POST', '/users', staffAcc, 201);
check('mot de passe jamais renvoyé', su && !('password' in su));
await expect('Identifiant en double (casse ignorée)', 'POST', '/users', { ...staffAcc, username: staffAcc.username.toUpperCase(), email: `x${uid}@koulwakel.tn` }, 409);
await expect('Mot de passe faible', 'POST', '/users', { ...staffAcc, username: `faible${uid}`, email: `f${uid}@koulwakel.tn`, password: 'abcdefgh' }, 400);
await expect('Compte client sans fiche client', 'POST', '/users', { ...staffAcc, username: `cli${uid}`, email: `c${uid}@koulwakel.tn`, roles: ['CUSTOMER'] }, 400);
await expect('Sans rôle', 'POST', '/users', { ...staffAcc, username: `vide${uid}`, email: `v${uid}@koulwakel.tn`, roles: [] }, 400);
const SU = [staffAcc.username, staffAcc.password];
await expect('Le nouveau compte se connecte', 'GET', '/orders?size=1', undefined, 200, SU);
const staffUpdate = enabled => ({ email: staffAcc.email, fullName: staffAcc.fullName, roles: ['STAFF'], enabled });
await expect('Désactiver', 'PUT', `/users/${su.id}`, staffUpdate(false), 200);
const disabled = await call('GET', '/me', undefined, {}, SU);
check('compte désactivé -> 401 « désactivé »', disabled.status === 401 && /désactivé/.test(disabled.body?.message), JSON.stringify(disabled.body));
const disabledWeb = await webLogin(SU);
check('connexion web d\'un compte désactivé -> /connexion?disabled', disabledWeb.response.status === 302
  && disabledWeb.response.location.includes('/connexion?disabled'), disabledWeb.response.location);
await expect('Réinitialiser le mot de passe', 'PATCH', `/users/${su.id}/password`, { newPassword: 'Nouveau2026' }, 204);
await expect('Réactiver', 'PUT', `/users/${su.id}`, staffUpdate(true), 200);
await expect('Ancien mot de passe refusé', 'GET', '/me', undefined, 401, SU);
await expect('Nouveau mot de passe accepté', 'GET', '/me', undefined, 200, [staffAcc.username, 'Nouveau2026']);
const self = roles => ({ email: adminMe.email, fullName: adminMe.fullName, roles, enabled: true });
await expect('Se désactiver soi-même', 'PUT', `/users/${adminMe.id}`, { ...self(['ADMIN']), enabled: false }, 409);
await expect('Se retirer le rôle ADMIN', 'PUT', `/users/${adminMe.id}`, self(['STAFF']), 409);
await expect('Se supprimer soi-même', 'DELETE', `/users/${adminMe.id}`, undefined, 409);
await expect('Supprimer le compte STAFF', 'DELETE', `/users/${su.id}`, undefined, 204);
await expect('Compte supprimé', 'GET', `/users/${su.id}`, undefined, 404);

console.log('\n== Sécurité : parcours complet d\'un nouveau livreur');
const dp2 = await expect('(admin) fiche livreur', 'POST', '/delivery-persons',
  { firstName: 'Yassine', lastName: `Route${uid}`, phone: '+216 50 000 333', email: `yassine${uid}@koulwakel.tn`, available: true }, 201);
const courierAcc = { username: `yassine${uid}`, email: `yassine${uid}@koulwakel.tn`, fullName: `Yassine Route${uid}`, password: 'Livraison2026',
  roles: ['DELIVERY_PERSON'], enabled: true, deliveryPersonId: dp2.id };
const cu = await expect('(admin) compte livreur rattaché à la fiche', 'POST', '/users', courierAcc, 201);
check('rattachement visible', cu?.deliveryPersonId === dp2.id);
await expect('Deuxième compte sur la même fiche', 'POST', '/users', { ...courierAcc, username: `bis${uid}`, email: `bis${uid}@koulwakel.tn` }, 409);
const YA = [courierAcc.username, courierAcc.password];
const none = await expect('Aucune livraison au départ', 'GET', '/me/deliveries', undefined, 200, YA);
check('liste vide', none.totalElements === 0);
await expect('(staff) affecter la livraison du client', 'PUT', `/deliveries/${mo2.delivery.id}/assign`, { deliveryPersonId: dp2.id }, 200, STAFF);
const assigned = await expect('Livraisons en cours', 'GET', '/me/deliveries?active=true', undefined, 200, YA);
check('la livraison affectée apparaît', assigned.content.length === 1 && assigned.content[0].id === mo2.delivery.id);
await expect('Le livreur Sami ne la voit pas', 'GET', `/me/deliveries/${mo2.delivery.id}`, undefined, 404, COURIER);
await expect('Départ avant que la commande soit prête', 'PATCH', `/me/deliveries/${mo2.delivery.id}/start`, undefined, 409, YA);
await expect('(staff) en préparation', 'PATCH', `/orders/${mo2.id}/status`, { status: 'EN_PREPARATION' }, 200, STAFF);
await expect('(staff) prête', 'PATCH', `/orders/${mo2.id}/status`, { status: 'PRETE' }, 200, STAFF);
const started = await expect('Départ', 'PATCH', `/me/deliveries/${mo2.delivery.id}/start`, undefined, 200, YA);
check('EN_COURS', started.status === 'EN_COURS');
await expect('Se déclarer disponible pendant la course', 'PATCH', '/me/availability?available=true', undefined, 409, YA);
const delivered = await expect('Livrée', 'PATCH', `/me/deliveries/${mo2.delivery.id}/complete`, undefined, 200, YA);
check('LIVREE', delivered.status === 'LIVREE');
const clientView = await expect('Le client voit sa commande', 'GET', `/me/orders/${mo2.id}`, undefined, 200, CLIENT);
check('commande LIVREE et payée', clientView.status === 'LIVREE' && clientView.paid === true);
await expect('Se déclarer indisponible', 'PATCH', '/me/availability?available=false', undefined, 200, YA);
await expect('Puis disponible', 'PATCH', '/me/availability?available=true', undefined, 200, YA);
await expect('(admin) supprimer le compte livreur', 'DELETE', `/users/${cu.id}`, undefined, 204);
check('la fiche livreur et son historique sont conservés', (await call('GET', `/delivery-persons/${dp2.id}`)).body?.id === dp2.id);

console.log('\n== Sécurité : inscription et mot de passe');
const reg = { firstName: 'Lina', lastName: `Nouvelle${uid}`, username: `lina${uid}`, email: `lina${uid}@example.com`, phone: '+216 20 555 666',
  password: 'Bienvenue2026', confirmPassword: 'Bienvenue2026' };
const acc = await expect('Inscription', 'POST', '/auth/register', reg, 201, ANONYMOUS);
check('rôle CUSTOMER et fiche client créée', JSON.stringify(acc.roles) === '["CUSTOMER"]' && acc.customerId > 0);
await expect('Identifiant déjà pris', 'POST', '/auth/register', { ...reg, email: `autre${uid}@example.com` }, 409, ANONYMOUS);
await expect('Email déjà pris', 'POST', '/auth/register', { ...reg, username: `lina2${uid}` }, 409, ANONYMOUS);
await expect('Mot de passe sans chiffre', 'POST', '/auth/register',
  { ...reg, username: `l3${uid}`, email: `l3${uid}@example.com`, password: 'motdepasse', confirmPassword: 'motdepasse' }, 400, ANONYMOUS);
await expect('Confirmation différente', 'POST', '/auth/register',
  { ...reg, username: `l4${uid}`, email: `l4${uid}@example.com`, confirmPassword: 'Autre2026' }, 400, ANONYMOUS);
await expect('Identifiant invalide', 'POST', '/auth/register', { ...reg, username: 'a b', email: `l5${uid}@example.com` }, 400, ANONYMOUS);
const LINA = [reg.username, reg.password];
const linaMe = await expect('Connexion du nouveau client', 'GET', '/me', undefined, 200, LINA);
check('même fiche client', linaMe?.customerId === acc.customerId);
const linaOrders = await expect('Ses commandes', 'GET', '/me/orders', undefined, 200, LINA);
check('aucune commande', linaOrders.totalElements === 0);
const guest = await expect('(admin) client venu sans compte', 'POST', '/customers',
  { firstName: 'Hedi', lastName: `Invite${uid}`, email: `hedi${uid}@example.com`, phone: '+216 23 456 789' }, 201);
const hedi = { firstName: 'Hedi', lastName: `Invite${uid}`, username: `hedi${uid}`, email: `hedi${uid}@example.com`, phone: '+216 99 999 999',
  password: 'Bienvenue2026', confirmPassword: 'Bienvenue2026' };
await expect('Email déjà connu du restaurant, autre téléphone', 'POST', '/auth/register', hedi, 409, ANONYMOUS);
const claimed = await expect('Email déjà connu, même téléphone', 'POST', '/auth/register', { ...hedi, phone: '+21623456789' }, 201, ANONYMOUS);
check('compte rattaché à la fiche existante (historique conservé)', claimed?.customerId === guest.id);
const pw = (current, next, confirm = next) => ({ currentPassword: current, newPassword: next, confirmPassword: confirm });
await expect('Mot de passe actuel incorrect', 'PUT', '/me/password', pw('Mauvais2026', 'Changement2026'), 400, LINA);
await expect('Nouveau identique à l\'actuel', 'PUT', '/me/password', pw(reg.password, reg.password), 400, LINA);
await expect('Confirmation différente', 'PUT', '/me/password', pw(reg.password, 'Changement2026', 'Autre2026'), 400, LINA);
await expect('Changer son mot de passe', 'PUT', '/me/password', pw(reg.password, 'Changement2026'), 204, LINA);
await expect('Ancien mot de passe refusé', 'GET', '/me', undefined, 401, LINA);
await expect('Nouveau mot de passe accepté', 'GET', '/me', undefined, 200, [reg.username, 'Changement2026']);
await expect('Changer sans être connecté', 'PUT', '/me/password', pw('x', 'Changement2026'), 401, ANONYMOUS);

console.log('\n== Sécurité : pages web et session navigateur (cookie + CSRF)');
const web = new Browser();
let r = await web.request('GET', '/compte');
check('/compte anonyme -> redirection vers /connexion', r.status === 302 && r.location.includes('/connexion'), `${r.status} ${r.location}`);
let page = await web.request('GET', '/connexion');
check('page de connexion avec jeton CSRF', page.status === 200 && !!hiddenCsrf(page.text));
r = await web.request('POST', '/connexion', { form: { username: 'client', password: 'client123' } });
check('formulaire sans jeton CSRF -> 403', r.status === 403, `${r.status}`);
r = await web.request('POST', '/connexion', { form: { username: 'client', password: 'mauvais', _csrf: hiddenCsrf(page.text) } });
check('mauvais mot de passe -> /connexion?error', r.status === 302 && r.location.includes('/connexion?error'), `${r.status} ${r.location}`);
page = await web.request('GET', '/connexion');
r = await web.request('POST', '/connexion', { form: { username: 'client', password: 'client123', _csrf: hiddenCsrf(page.text) } });
check('connexion -> redirection vers /compte', r.status === 302 && r.location.includes('/compte'), `${r.status} ${r.location}`);
const accountPage = await web.request('GET', '/compte');
const csrfToken = metaContent(accountPage.text, '_csrf'), csrfHeader = metaContent(accountPage.text, '_csrf_header');
check('espace client affiché (nom, commandes) avec jeton CSRF', accountPage.status === 200 && accountPage.text.includes('Yasmine')
  && accountPage.text.includes('Mes dernières commandes') && !!csrfToken && !!csrfHeader);
const sessionMe = await web.request('GET', '/api/me');
check('API appelée avec le cookie de session (sans HTTP Basic)', sessionMe.status === 200 && sessionMe.json().username === 'client');
const webBooking = { date: tomorrow, time: '20:30', partySize: 3 };
r = await web.request('POST', '/api/me/reservations', { json: webBooking });
check('écriture API sans jeton CSRF -> 403 « Jeton CSRF »', r.status === 403 && r.text.includes('CSRF'), `${r.status} ${r.text.slice(0, 150)}`);
r = await web.request('POST', '/api/me/reservations', { json: webBooking, headers: { [csrfHeader]: csrfToken } });
check('écriture API avec jeton CSRF -> 201', r.status === 201, `${r.status} ${r.text.slice(0, 150)}`);
if (r.status === 201) {
  r = await web.request('PATCH', `/api/me/reservations/${r.json().id}/cancel`, { headers: { [csrfHeader]: csrfToken } });
  check('annulation avec jeton CSRF -> 200', r.status === 200);
}
r = await web.request('GET', '/admin');
check('client sur /admin -> page 403', r.status === 403 && r.text.includes('Accès refusé'), `${r.status}`);
r = await web.request('GET', '/livreur');
check('client sur /livreur -> 403', r.status === 403, `${r.status}`);
r = await web.request('POST', '/deconnexion', { form: { _csrf: csrfToken } });
check('déconnexion -> /connexion?logout', r.status === 302 && r.location.includes('/connexion?logout'), `${r.status} ${r.location}`);
r = await web.request('GET', '/api/me');
check('après déconnexion, l\'ancienne session ne donne plus accès à l\'API (401)', r.status === 401, `${r.status}`);
const courierWeb = await webLogin(COURIER);
check('connexion web du livreur', courierWeb.response.status === 302 && courierWeb.response.location.includes('/compte'));
r = await courierWeb.browser.request('GET', '/compte');
check('le livreur voit ses livraisons sur /compte', r.status === 200 && r.text.includes('Sami'));
r = await courierWeb.browser.request('GET', '/admin/commandes');
check('livreur sur /admin -> 403', r.status === 403, `${r.status}`);
const adminWeb = await webLogin(ADMIN);
r = await adminWeb.browser.request('GET', '/compte');
check('l\'administrateur voit les indicateurs du jour sur /compte', r.status === 200 && r.text.includes('DT'));
const visitor = new Browser();
page = await visitor.request('GET', '/inscription');
const regToken = hiddenCsrf(page.text);
r = await visitor.request('POST', '/inscription', { form: { _csrf: regToken, firstName: '', lastName: 'X', email: 'pas-un-email', phone: '12',
  username: 'a', password: 'court', confirmPassword: 'autre' } });
check('inscription invalide : formulaire réaffiché avec les erreurs', r.status === 200 && (r.text.match(/is-invalid/g) || []).length >= 4,
  `${r.status} ${(r.text.match(/is-invalid/g) || []).length}`);
r = await visitor.request('POST', '/inscription', { form: { _csrf: regToken, firstName: 'Sonia', lastName: `Web${uid}`, email: `sonia${uid}@example.com`,
  phone: '+216 20 777 888', username: `sonia${uid}`, password: 'Bienvenue2026', confirmPassword: 'Bienvenue2026' } });
check('inscription valide -> /connexion?registered', r.status === 302 && r.location.includes('/connexion?registered'), `${r.status} ${r.location}`);
await expect('Le compte créé par le formulaire fonctionne', 'GET', '/me', undefined, 200, [`sonia${uid}`, 'Bienvenue2026']);

// ---------------------------------------------------------------- 8. Site public et espace client (Sprint 5)
// Navigation réelle : pages Thymeleaf, formulaires avec jeton CSRF, appels AJAX du panier (X-Requested-With).
const ajaxHeaders = html => ({ 'X-Requested-With': 'XMLHttpRequest', Accept: 'application/json',
  [metaContent(html, '_csrf_header')]: metaContent(html, '_csrf') });
const inputValue = (html, id) => ((html.match(new RegExp(`id="${id}"[^>]*value="([^"]*)"`)) || [])[1] || '')
  .replace(/&#39;/g, "'").replace(/&amp;/g, '&');

console.log('\n== Site public : pages');
const allDishes = (await call('GET', '/dishes?size=100')).body.content;
const freeDishes = allDishes.filter(d => d.available);
const [dishA, dishB, dishC] = freeDishes;
const site = new Browser();
// Thymeleaf échappe & et l'apostrophe : on compare les noms tels qu'ils sont écrits dans le HTML
const escHtml = s => s.replace(/&/g, '&amp;').replace(/'/g, '&#39;').replace(/"/g, '&quot;');
for (const [path, marker] of [
  ['/', 'Voir le menu'], ['/menu', 'plats trouvés'], [`/menu?categorie=${dishA.categoryId}&tri=prix-asc`, escHtml(dishA.categoryName)],
  ['/menu?q=zzzqqq', 'Aucun plat ne correspond'], [`/menu/${dishA.id}`, escHtml(dishA.name)], ['/panier', 'Votre panier est vide'],
  ['/reservation', 'Tables disponibles'], ['/reservation/suivi', 'Retrouver ma réservation'], ['/livraison', 'Commander en 4 étapes'],
  ['/a-propos', 'Notre cuisine'], ['/contact', 'Envoyer un message']]) {
  r = await site.request('GET', path);
  check(`GET ${path} -> 200`, r.status === 200 && r.text.includes(marker), `${r.status}`);
}
r = await site.request('GET', '/');
check('nom du restaurant : KOUL & WAKEL partout, plus aucune trace de LA TABLE',
  r.text.includes('<title>Accueil | KOUL &amp; WAKEL</title>') && r.text.includes('Restaurant · Tunis') && !/LA TABLE/.test(r.text));
check('accueil : sections « Ce qui fait la différence » et avis retirées, pied de page sans phrase',
  !r.text.includes('Ce qui fait la différence') && !r.text.includes('Un repas, des souvenirs')
  && !r.text.includes('Avis présentés') && !r.text.includes('Cuisiné avec soin') && !r.text.includes('servie avec le cœur'));
for (const p of ['/menu', '/a-propos', '/contact', '/livraison', '/connexion', '/inscription', '/reservation']) {
  const t = (await site.request('GET', p)).text;
  check(`${p} : aucune mention de LA TABLE, de projet ou de données de démonstration`,
    !/LA TABLE/.test(t) && !/projet|démonstration|fictif/i.test(t));
}
r = await site.request('GET', '/menu');
check('pagination : pas de lien vers une page -1 ni au-delà de la dernière', !r.text.includes('page=-1'));
r = await site.request('GET', '/livraison');
check('textes accentués de la configuration correctement encodés (Sidi Bou Saïd, 35 à 50 minutes)',
  r.text.includes('Sidi Bou Saïd') && r.text.includes('35 à 50 minutes'));
r = await site.request('GET', '/menu/999999');
check('plat inexistant -> page 404', r.status === 404 && r.text.includes('Page introuvable'), `${r.status}`);
r = await site.request('GET', '/menu?categorie=abc');
check('paramètre invalide -> page 404 (pas d\'erreur 500)', r.status === 404, `${r.status}`);
r = await site.request('GET', '/menu?q=' + encodeURIComponent(dishB.name.split(' ')[0]));
check('recherche sur la carte', r.status === 200 && r.text.includes(escHtml(dishB.name)));
r = await site.request('GET', '/menu');
const menuSections = [...r.text.matchAll(/<h2 id="titre-categorie-\d+">([^<]+)<\/h2>/g)].map(m => m[1]);
check('carte complète rangée par catégorie, sur une seule page',
  menuSections.length >= 6 && menuSections[0] === 'Entrées' && !r.text.includes('lt-pagination'), menuSections.join(', '));
r = await site.request('GET', '/menu?tri=prix-asc');
check('carte triée : grille simple paginée, sans les parties', !r.text.includes('titre-categorie-') && r.text.includes('lt-pagination'));
check("logo K&W dans l'en-tête et horaires 7j/7", r.text.includes('/images/logo-kw.svg') && r.text.includes('7j/7'));
r = await site.request('GET', '/images/favicon.svg');
check("icône d'onglet K&W servie", r.status === 200 && r.text.includes('K&amp;W'), `${r.status}`);

console.log('\n== Panier (session)');
page = await site.request('GET', '/menu');
const menuCsrf = hiddenCsrf(page.text);
r = await site.request('POST', '/panier/ajouter', { form: { dishId: dishA.id, quantity: 2 } });
check('ajout sans jeton CSRF -> 403', r.status === 403, `${r.status}`);
r = await site.request('POST', '/panier/ajouter', { form: { _csrf: menuCsrf, dishId: dishA.id, quantity: 2, back: '/menu' } });
check('ajout classique -> retour à la carte', r.status === 302 && r.location.endsWith('/menu'), `${r.status} ${r.location}`);
r = await site.request('POST', '/panier/ajouter', { form: { _csrf: menuCsrf, dishId: dishA.id, quantity: 1, back: 'https://exemple.com' } });
check('redirection externe refusée (retour sur le site)', r.status === 302 && !r.location.includes('exemple.com'), r.location);
page = await site.request('GET', '/panier');
check('panier : plat, quantité 3 et badge', page.text.includes(dishA.name) && /data-cart-count[^>]*>3</.test(page.text));
const cartHeaders = ajaxHeaders(page.text);
r = await site.request('POST', '/panier/ajouter', { form: { dishId: dishB.id, quantity: 1 }, headers: cartHeaders });
let cartJson = r.json();
check('ajout AJAX -> JSON (4 portions)', r.status === 200 && cartJson.cart.itemCount === 4 && /ajouté/.test(cartJson.message), r.text.slice(0, 200));
r = await site.request('POST', '/panier/modifier', { form: { dishId: dishB.id, quantity: 4 }, headers: cartHeaders });
cartJson = r.json();
const expectedSubtotal = 3 * Number(dishA.price) + 4 * Number(dishB.price);
check('modification AJAX : quantité et sous-total recalculés', r.status === 200 && cartJson.cart.itemCount === 7
  && near(Number(cartJson.cart.subtotal), expectedSubtotal), `${cartJson.cart?.subtotal} / ${expectedSubtotal}`);
r = await site.request('POST', '/panier/modifier', { form: { dishId: dishB.id, quantity: 25 }, headers: cartHeaders });
check('plus de 20 portions refusées (409)', r.status === 409 && r.json().cart.itemCount === 7, `${r.status}`);
r = await site.request('POST', '/panier/ajouter', { form: { dishId: 999999, quantity: 1 }, headers: cartHeaders });
check('plat inconnu (AJAX) -> 404 avec message', r.status === 404 && r.json().message, `${r.status}`);
const offDish = allDishes.find(d => !d.available);
if (offDish) {
  r = await site.request('POST', '/panier/ajouter', { form: { dishId: offDish.id, quantity: 1 }, headers: cartHeaders });
  check('plat indisponible (AJAX) -> 409', r.status === 409 && /pas disponible/.test(r.json().message), `${r.status}`);
}
r = await site.request('POST', '/panier/supprimer', { form: { dishId: dishB.id }, headers: cartHeaders });
check('suppression AJAX -> 3 portions', r.status === 200 && r.json().cart.itemCount === 3 && r.json().cart.lines.length === 1);

console.log('\n== Validation de commande (client)');
r = await site.request('GET', '/commande');
check('visiteur sur /commande -> connexion', r.status === 302 && r.location.includes('/connexion'), `${r.status} ${r.location}`);
page = await site.request('GET', '/connexion');
check('page de connexion : panier conservé signalé', page.text.includes('est conservé'));
r = await site.request('POST', '/connexion', { form: { username: CLIENT[0], password: CLIENT[1], _csrf: hiddenCsrf(page.text) } });
check('connexion -> retour à la commande', r.status === 302 && r.location.includes('/commande'), r.location);
page = await site.request('GET', '/commande');
check('panier conservé après connexion', page.status === 200 && page.text.includes(dishA.name), `${page.status}`);
let checkoutCsrf = hiddenCsrf(page.text);
r = await site.request('POST', '/commande', { form: { _csrf: checkoutCsrf, type: 'LIVRAISON', contactName: '', contactPhone: '12', address: '' } });
check('livraison sans adresse ni nom -> erreurs', r.status === 200 && (r.text.match(/is-invalid/g) || []).length >= 3,
  `${r.status} ${(r.text.match(/is-invalid/g) || []).length}`);
r = await site.request('POST', '/commande', { form: { _csrf: checkoutCsrf, type: 'SUR_PLACE' } });
check('sur place sans table -> erreur', r.status === 200 && r.text.includes('Choisissez une table'));
const busyTable = (await call('GET', '/tables?status=DISPONIBLE')).body[0];
await call('PATCH', `/tables/${busyTable.id}/status?status=OCCUPEE`, undefined, {}, STAFF);
r = await site.request('POST', '/commande', { form: { _csrf: checkoutCsrf, type: 'SUR_PLACE', tableId: busyTable.id } });
check('table occupée par un autre client -> refusée', r.status === 200 && r.text.includes('déjà occupée'), `${r.status}`);
await call('PATCH', `/tables/${busyTable.id}/status?status=DISPONIBLE`, undefined, {}, STAFF);
r = await site.request('POST', '/commande', { form: { _csrf: checkoutCsrf, type: 'LIVRAISON', contactName: `Destinataire ${uid}`,
  contactPhone: '+216 20 111 222', address: '5 rue du Test, Tunis', instructions: '2e étage', notes: 'Sans oignons' } });
const orderPath = r.location.replace(ROOT, '');
check('commande validée -> page de suivi', r.status === 302 && /\/compte\/commandes\/\d+$/.test(orderPath), `${r.status} ${r.location}`);
const webOrderId = Number(orderPath.split('/').pop());
page = await site.request('GET', orderPath);
check('page de suivi : message, frise et destinataire', page.status === 200 && page.text.includes('est enregistrée')
  && page.text.includes('lt-timeline') && page.text.includes(`Destinataire ${uid}`));
const webOrder = await expect('Commande visible dans l\'API du client', 'GET', `/me/orders/${webOrderId}`, undefined, 200, CLIENT);
check('commande : livraison, total = plats + frais, contact enregistré', webOrder.type === 'LIVRAISON'
  && near(Number(webOrder.totalAmount), 3 * Number(dishA.price) + 5) && webOrder.delivery?.contactName === `Destinataire ${uid}`
  && webOrder.notes === 'Sans oignons', JSON.stringify(webOrder).slice(0, 200));
page = await site.request('GET', '/panier');
check('panier vidé après la commande', page.text.includes('Votre panier est vide'));
r = await site.request('GET', '/commande');
check('commande avec panier vide -> retour à la carte', r.status === 302 && r.location.includes('/menu'), r.location);
page = await site.request('GET', '/compte/commandes');
check('« Mes commandes » liste la commande', page.status === 200 && page.text.includes(webOrder.orderNumber));
const myCustomerId = (await call('GET', '/me', undefined, {}, CLIENT)).body.customerId;
const otherOrder = (await call('GET', '/orders?size=100')).body.content.find(o => o.customerId !== myCustomerId);
r = await site.request('GET', `/compte/commandes/${otherOrder.id}`);
check('commande d\'un autre client -> 404', r.status === 404, `${r.status}`);
page = await site.request('GET', orderPath);
r = await site.request('POST', `${orderPath}/annuler`, { form: { _csrf: hiddenCsrf(page.text) } });
check('annulation depuis l\'espace client', r.status === 302 && r.location.endsWith(orderPath), r.location);
check('commande annulée en base', (await call('GET', `/me/orders/${webOrderId}`, undefined, {}, CLIENT)).body.status === 'ANNULEE');
page = await site.request('GET', orderPath);
r = await site.request('POST', `${orderPath}/annuler`, { form: { _csrf: hiddenCsrf(page.text) } });
page = await site.request('GET', orderPath);
check('seconde annulation refusée avec message', page.text.includes('alert-danger'));

const takeAway = await expect('Commande à emporter (pour le suivi)', 'POST', '/me/orders',
  { type: 'A_EMPORTER', items: [{ dishId: dishA.id, quantity: 1 }] }, 201, CLIENT);
await expect('Le restaurant confirme la commande', 'PATCH', `/orders/${takeAway.id}/status`, { status: 'CONFIRMEE' }, 200, STAFF);
page = await site.request('GET', `/compte/commandes/${takeAway.id}`);
check("commande déjà confirmée : numéro du restaurant, plus de bouton d'annulation", page.status === 200
  && page.text.includes('déjà confirmée') && page.text.includes('href="tel:+21671245300"') && !page.text.includes('/annuler"'), `${page.status}`);
check('règlement indiqué simplement (à régler au restaurant)', page.text.includes('À régler au restaurant'));
page = await site.request('GET', '/compte');
check('« Mon compte » du client : aide et numéro du restaurant', page.status === 200 && page.text.includes('Une question ?')
  && !page.text.includes("Vos droits d'accès"), `${page.status}`);
page = await site.request('GET', '/');
check('accueil : le client est accueilli par son prénom', page.text.includes('Bonjour Yasmine'));
const staffWeb = await webLogin(STAFF);
r = await staffWeb.browser.request('GET', '/commande');
check('personnel sur /commande -> 403', r.status === 403, `${r.status}`);
page = await staffWeb.browser.request('GET', '/menu');
await staffWeb.browser.request('POST', '/panier/ajouter', { form: { dishId: dishA.id, quantity: 1 }, headers: ajaxHeaders(page.text) });
r = await staffWeb.browser.request('GET', '/panier');
check('panier du personnel : commande en ligne réservée aux clients', r.status === 200 && r.text.includes('réservée aux comptes clients'));

console.log('\n== Réservation en ligne');
const resDay = localDate(new Date(Date.now() + 12 * 86400000));
const visitorRes = new Browser();
page = await visitorRes.request('GET', `/reservation?date=${resDay}&time=19:30&personnes=4`);
check('vérification des disponibilités (sans JavaScript)', page.status === 200 && /tables? libres? pour ce créneau/.test(page.text));
const freeTable = (await call('GET', `/tables/available?date=${resDay}&time=19:30&partySize=4`, undefined, {}, ANONYMOUS)).body[0];
const resCsrf = hiddenCsrf(page.text);
const resForm = { _csrf: resCsrf, date: resDay, time: '19:30', partySize: 4, firstName: 'Nadia', lastName: `Web${uid}`,
  phone: '+216 98 765 432', email: `nadia${uid}@example.com`, comment: 'Près de la fenêtre', tableId: freeTable.id };
r = await visitorRes.request('POST', '/reservation', { form: { ...resForm, email: 'invalide', date: yesterday } });
check('réservation invalide -> erreurs affichées', r.status === 200 && (r.text.match(/is-invalid/g) || []).length >= 2);
r = await visitorRes.request('POST', '/reservation', { form: resForm });
check('réservation -> confirmation', r.status === 302 && r.location.includes('/reservation/confirmation'), `${r.status} ${r.location}`);
page = await visitorRes.request('GET', '/reservation/confirmation');
const resRef = (page.text.match(/RES-[0-9A-Z-]+/) || [])[0];
check('confirmation : référence et table choisie', page.status === 200 && resRef && page.text.includes(`N° ${freeTable.number}`), resRef);
r = await visitorRes.request('GET', '/reservation/confirmation');
check('confirmation rechargée -> retour au formulaire', r.status === 302 && r.location.includes('/reservation'));
r = await visitorRes.request('POST', '/reservation', { form: { ...resForm, email: `autre${uid}@example.com`, time: '20:00' } });
check('même table sur un créneau qui chevauche -> refusée', r.status === 200 && r.text.includes('alert-danger'), `${r.status}`);
const stillFree = (await call('GET', `/tables/available?date=${resDay}&time=20:00&partySize=4`, undefined, {}, ANONYMOUS)).body;
check('la table réservée n\'est plus proposée sur ce créneau', !stillFree.some(t => t.id === freeTable.id));
page = await visitorRes.request('GET', '/reservation/suivi');
const trackCsrf = hiddenCsrf(page.text);
r = await visitorRes.request('POST', '/reservation/suivi', { form: { _csrf: trackCsrf, reference: resRef, email: 'faux@example.com' } });
check('suivi avec un mauvais email -> introuvable', r.status === 200 && r.text.includes('alert-danger') && !r.text.includes('Annuler ma réservation'));
r = await visitorRes.request('POST', '/reservation/suivi', { form: { _csrf: trackCsrf, reference: resRef, email: `NADIA${uid}@example.com` } });
check('suivi par référence + email (casse ignorée)', r.status === 200 && r.text.includes('Annuler ma réservation') && r.text.includes('En attente'));
r = await visitorRes.request('POST', '/reservation/suivi/annuler', { form: { _csrf: trackCsrf, reference: resRef, email: `nadia${uid}@example.com` } });
check('annulation par le visiteur -> redirection', r.status === 302 && r.location.endsWith('/reservation/suivi'), `${r.status} ${r.location}`);
page = await visitorRes.request('GET', '/reservation/suivi');
check('après annulation : message et réservation affichés', page.text.includes('est annulée') && page.text.includes('Annulée') && !page.text.includes('Annuler ma réservation'));
page = await visitorRes.request('GET', '/reservation/suivi');
check('message affiché une seule fois (attribut flash)', !page.text.includes('est annulée') && !page.text.includes('Annulée'));
const cancelledRes = await expect('Réservation annulée visible par le personnel', 'GET', `/reservations/reference/${resRef}`, undefined, 200, STAFF);
check('statut ANNULEE en base', cancelledRes.status === 'ANNULEE');

page = await site.request('GET', '/reservation');
check('client : coordonnées pré-remplies et non modifiables', page.text.includes('readonly') && page.text.includes('Trabelsi'));
r = await site.request('POST', '/reservation', { form: { _csrf: hiddenCsrf(page.text), date: resDay, time: '12:30', partySize: 2,
  firstName: 'Usurpation', lastName: 'Test', phone: '+216 20 000 000', email: 'autre@example.com', comment: '' } });
check('réservation du client -> confirmation', r.status === 302 && r.location.includes('/confirmation'), `${r.status}`);
page = await site.request('GET', '/reservation/confirmation');
const clientRef = (page.text.match(/RES-[0-9A-Z-]+/) || [])[0];
check('la réservation est au nom du compte (pas des champs envoyés)', page.text.includes('Trabelsi') && !page.text.includes('Usurpation'));
const clientRes = (await call('GET', '/me/reservations?size=50', undefined, {}, CLIENT)).body.content.find(x => x.reference === clientRef);
page = await site.request('GET', '/compte/reservations');
check('« Mes réservations » : référence et bouton d\'annulation', page.text.includes(clientRef)
  && page.text.includes(`/compte/reservations/${clientRes.id}/annuler`));
r = await site.request('POST', `/compte/reservations/${clientRes.id}/annuler`, { form: { _csrf: hiddenCsrf(page.text) } });
page = await site.request('GET', '/compte/reservations');
check('annulation depuis l\'espace client', r.status === 302 && page.text.includes('a été annulée'));

console.log('\n== Contact et profil');
page = await visitorRes.request('GET', '/contact');
const contactCsrf = hiddenCsrf(page.text);
r = await visitorRes.request('POST', '/contact', { form: { _csrf: contactCsrf, fullName: '', email: 'x', subject: '', message: 'court' } });
check('message de contact invalide -> erreurs', r.status === 200 && (r.text.match(/is-invalid/g) || []).length >= 4);
r = await visitorRes.request('POST', '/contact', { form: { _csrf: contactCsrf, fullName: 'Karim Test', email: `karim${uid}@example.com`,
  phone: '', subject: 'Réservation de groupe ou événement', message: `Bonjour, une table pour 15 personnes samedi ? Réf ${uid}` } });
check('message de contact envoyé -> confirmation', r.status === 302 && r.location.endsWith('/contact'));
page = await visitorRes.request('GET', '/contact');
check('confirmation affichée', page.text.includes('bien été envoyé'));
const inbox = await expect('Messages non traités (personnel)', 'GET', '/contact-messages?handled=false&size=50', undefined, 200, STAFF);
const sent = inbox.content.find(m => m.message.includes(uid));
check('le message est enregistré en base', !!sent && sent.email === `karim${uid}@example.com` && sent.handled === false);
await expect('Messages de contact interdits au client', 'GET', '/contact-messages', undefined, 403, CLIENT);
await expect('Messages de contact sans authentification', 'GET', '/contact-messages', undefined, 401, ANONYMOUS);
const handled = await expect('Marquer comme traité', 'PATCH', `/contact-messages/${sent.id}/handled?handled=true`, undefined, 200, STAFF);
check('message traité daté', handled.handled === true && !!handled.handledAt);
await expect('Suppression par le personnel interdite', 'DELETE', `/contact-messages/${sent.id}`, undefined, 403, STAFF);
await expect('Suppression par l\'administrateur', 'DELETE', `/contact-messages/${sent.id}`, undefined, 204);

page = await site.request('GET', '/compte');
const profile = { firstName: inputValue(page.text, 'firstName'), lastName: inputValue(page.text, 'lastName'),
  phone: inputValue(page.text, 'phone'), address: inputValue(page.text, 'address') };
check('« Mon compte » : formulaire de coordonnées pré-rempli', profile.lastName === 'Trabelsi' && profile.phone.length > 7, JSON.stringify(profile));
r = await site.request('POST', '/compte/profil', { form: { _csrf: hiddenCsrf(page.text), ...profile, phone: 'abc' } });
check('coordonnées invalides -> erreur', r.status === 200 && r.text.includes('is-invalid'));
r = await site.request('POST', '/compte/profil', { form: { _csrf: hiddenCsrf(page.text), ...profile } });
check('coordonnées enregistrées', r.status === 302 && r.location.endsWith('/compte'));

// ---------------------------------------------------------------- 9. Espace de gestion /admin (Sprint 6)
// Les mêmes gestes que l'équipe dans le navigateur : pages Thymeleaf, formulaires avec jeton CSRF,
// message affiché sur la page où l'on est redirigé, vérification de l'effet réel par l'API.
const flashOf = html => ((html.match(/alert-(?:success|danger)[^>]*>\s*<i[^>]*><\/i><span>([^<]*)<\/span>/) || [])[1] || '')
  .replace(/&#39;/g, "'").replace(/&amp;/g, '&').replace(/&quot;/g, '"');
async function staffLogin(account) {
  const { browser, response } = await webLogin(account);
  const home = await browser.request('GET', '/admin');
  browser.csrf = hiddenCsrf(home.text);
  return { browser, response, home };
}
async function send(b, path, form = {}) {
  const res = await b.request('POST', path, { form: { _csrf: b.csrf, ...form } });
  const location = res.location.replace(ROOT, '');
  const shown = res.status === 302 ? await b.request('GET', location) : res;
  return { status: res.status, location, page: shown.text, msg: flashOf(shown.text) };
}
const idIn = (text, re) => Number((text.match(re) || [])[1]) || 0;
const orderState = async id => (await call('GET', `/orders/${id}`)).body;

console.log('\n== Gestion : connexion, pages et droits');
const adm = await staffLogin(ADMIN);
check('administrateur connecté -> tableau de bord /admin', adm.response.status === 302 && adm.response.location.endsWith('/admin'), adm.response.location);
check('tableau de bord : indicateurs, graphiques et commandes à confirmer', adm.home.status === 200
  && adm.home.text.includes('Chiffre d\'affaires du jour') && adm.home.text.includes('data-chart') && adm.home.text.includes('Commandes à confirmer'));
const stf = await staffLogin(STAFF);
check('personnel connecté -> /admin', stf.response.status === 302 && stf.response.location.endsWith('/admin'), stf.response.location);
const A = adm.browser, S = stf.browser;
for (const [path, marker] of [
  ['/admin/commandes', '<h1>Commandes</h1>'], ['/admin/commandes/historique', 'Historique'], ['/admin/commandes/nouvelle', 'Nouvelle commande'],
  ['/admin/reservations', 'Réservations'], ['/admin/tables', 'Tables'], ['/admin/livraisons', 'Livraisons'], ['/admin/livreurs', 'Livreurs'],
  ['/admin/carte/plats', 'Un plat indisponible'], ['/admin/carte/categories', 'Catégories de la carte'], ['/admin/stock', 'Stock des ingrédients'],
  ['/admin/stock/mouvements', 'Mouvements de stock'], ['/admin/clients', 'Nouveau client'], ['/admin/messages', 'Messages reçus'],
  ['/admin/statistiques', 'Plats les plus vendus'], ['/admin/utilisateurs', 'Comptes utilisateurs']]) {
  r = await A.request('GET', path);
  check(`(admin) ${path} -> 200`, r.status === 200 && r.text.includes(marker) && !/LA TABLE/.test(r.text) && !/démonstration|fictif/i.test(r.text), `${r.status}`);
}
r = await S.request('GET', '/admin');
check('(personnel) menu sans Statistiques ni Comptes', r.status === 200 && !r.text.includes('href="/admin/statistiques"')
  && !r.text.includes('href="/admin/utilisateurs"') && r.text.includes('href="/admin/stock"'));
for (const path of ['/admin/statistiques', '/admin/utilisateurs', '/admin/carte/plats/nouveau', '/admin/carte/categories/nouvelle',
  '/admin/tables/nouvelle', '/admin/stock/nouveau', '/admin/livreurs/nouveau', '/admin/carte/plats/1/modifier']) {
  r = await S.request('GET', path);
  check(`(personnel) ${path} -> page 403`, r.status === 403 && r.text.includes('Accès refusé'), `${r.status}`);
}
r = await S.request('GET', '/admin/carte/plats/1/recette');
check('(personnel) recette consultable, sans formulaire', r.status === 200 && r.text.includes('Quantité par portion') && !r.text.includes('Enregistrer la recette'));
r = await S.request('POST', '/admin/tables/1/etat', { form: { status: 'DISPONIBLE' } });
check('action sans jeton CSRF -> 403', r.status === 403, `${r.status}`);
r = await A.request('GET', '/admin/commandes/999999');
check('commande inexistante -> page 404', r.status === 404, `${r.status}`);

console.log('\n== Gestion : commande en livraison, du comptoir à la remise');
let res = await send(A, '/admin/livreurs/nouveau', { firstName: '', lastName: '', phone: '12', email: 'x', status: 'ACTIF' });
check('livreur invalide : formulaire réaffiché avec les erreurs', res.status === 200 && (res.page.match(/is-invalid/g) || []).length >= 4);
res = await send(A, '/admin/livreurs/nouveau', { firstName: 'Walid', lastName: `Course${uid}`, phone: '+216 55 123 456',
  email: `walid${uid}@koulwakel.tn`, available: 'true', _available: 'on', status: 'ACTIF' });
const walidId = idIn(res.location, /\/admin\/livreurs\/(\d+)/);
check('(admin) nouveau livreur -> sa fiche', res.status === 302 && walidId > 0 && res.msg.includes('ajouté'), `${res.status} ${res.location} ${res.msg}`);
const signature = async () => (await S.request('GET', '/admin/commandes/etat')).json().signature;
const sigBefore = await signature();
res = await send(S, '/admin/commandes/nouvelle', { type: 'LIVRAISON', customerId: '' });
check('commande vide : formulaire réaffiché avec les erreurs', res.status === 200 && res.page.includes('is-invalid'));
res = await send(S, '/admin/commandes/nouvelle', { type: 'LIVRAISON', customerId: '1', address: `12 rue de Marseille, Tunis ${uid}`,
  contactPhone: '+216 20 123 456', instructions: '2e étage', 'items[0].dishId': dishA.id, 'items[0].quantity': '2',
  'items[1].dishId': dishB.id, 'items[1].quantity': '1', 'items[2].dishId': '', 'items[2].quantity': '1' });
const counterOrderId = idIn(res.location, /\/admin\/commandes\/(\d+)/);
let counterOrder = await orderState(counterOrderId);
check('(personnel) commande saisie au comptoir -> sa fiche', res.status === 302 && counterOrder?.items?.length === 2 && !!counterOrder.delivery
  && res.msg.includes(counterOrder.orderNumber), `${res.status} ${res.location} ${res.msg}`);
check('la file des commandes signale le changement (signature)', (await signature()) !== sigBefore);
if (counterOrder.status === 'EN_ATTENTE') {
  res = await send(S, `/admin/commandes/${counterOrderId}/statut`, { status: 'CONFIRMEE', back: '/admin/commandes' });
  check('confirmer depuis la file -> retour à la file', res.status === 302 && res.location === '/admin/commandes' && res.msg.includes('confirmée'), res.msg);
}
res = await send(S, `/admin/livraisons/${counterOrder.delivery.id}/affecter`, { deliveryPersonId: String(walidId), back: '/admin/livraisons' });
check('affecter le livreur', res.msg.includes(`Course${uid}`) && (await orderState(counterOrderId)).delivery.status === 'ASSIGNEE', res.msg);
check('le livreur n\'est plus proposé (occupé)', !(await call('GET', '/delivery-persons/available')).body.some(p => p.id === walidId));
res = await send(S, `/admin/livraisons/${counterOrder.delivery.id}/depart`, { back: '/admin/livraisons' });
check('départ refusé tant que la cuisine n\'a pas fini', res.msg.length > 0 && (await orderState(counterOrderId)).status === 'CONFIRMEE', res.msg);
for (const status of ['EN_PREPARATION', 'PRETE']) {
  res = await send(S, `/admin/commandes/${counterOrderId}/statut`, { status, back: `/admin/commandes/${counterOrderId}` });
  check(`statut ${status}`, (await orderState(counterOrderId)).status === status, res.msg);
}
res = await send(S, `/admin/livraisons/${counterOrder.delivery.id}/depart`, { back: '/admin/livraisons' });
check('départ en livraison', (await orderState(counterOrderId)).status === 'EN_LIVRAISON', res.msg);
res = await send(S, `/admin/livraisons/${counterOrder.delivery.id}/livree`, { back: '/admin/livraisons' });
counterOrder = await orderState(counterOrderId);
check('livrée : commande LIVREE, payée, livreur de nouveau libre', counterOrder.status === 'LIVREE' && counterOrder.paid
  && (await call('GET', `/delivery-persons/${walidId}`)).body.available === true, res.msg);
r = await S.request('GET', `/admin/commandes/${counterOrderId}`);
check('fiche commande : étapes et total', r.status === 200 && r.text.includes(counterOrder.orderNumber) && r.text.includes('Livrée'));

res = await send(S, '/admin/commandes/nouvelle', { type: 'LIVRAISON', customerId: '1', address: `5 avenue de Carthage ${uid}`,
  contactPhone: '+216 20 123 456', 'items[0].dishId': dishC.id, 'items[0].quantity': '1' });
const failedId = idIn(res.location, /\/admin\/commandes\/(\d+)/);
let failedOrder = await orderState(failedId);
if (failedOrder.status === 'EN_ATTENTE') await send(S, `/admin/commandes/${failedId}/statut`, { status: 'CONFIRMEE' });
await send(S, `/admin/livraisons/${failedOrder.delivery.id}/affecter`, { deliveryPersonId: String(walidId) });
res = await send(S, `/admin/livraisons/${failedOrder.delivery.id}/echec`, { reason: 'Client absent', back: '/admin/livraisons?statut=ECHOUEE' });
failedOrder = await orderState(failedId);
check('échec de livraison : commande annulée, motif enregistré', failedOrder.status === 'ANNULEE' && failedOrder.delivery.status === 'ECHOUEE'
  && res.msg.includes('échec'), res.msg);
r = await S.request('POST', `/admin/commandes/${failedId}/supprimer`, { form: { _csrf: S.csrf } });
check('(personnel) suppression d\'une commande -> 403', r.status === 403, `${r.status}`);
res = await send(A, `/admin/commandes/${failedId}/supprimer`);
check('(admin) suppression de la commande annulée', res.location === '/admin/commandes/historique' && (await call('GET', `/orders/${failedId}`)).status === 404, res.msg);
res = await send(A, `/admin/livreurs/${walidId}/supprimer`);
check('livreur avec historique : suppression refusée (pluriel correct)', /a effectué \d+ livraisons? :/.test(res.msg), res.msg);
res = await send(A, `/admin/livreurs/${walidId}/modifier`, { firstName: 'Walid', lastName: `Course${uid}`, phone: '+216 55 123 456',
  email: `walid${uid}@koulwakel.tn`, _available: 'on', status: 'INACTIF' });
check('(admin) livreur passé inactif', (await call('GET', `/delivery-persons/${walidId}`)).body.status === 'INACTIF', res.msg);

console.log('\n== Gestion : stock');
res = await send(A, '/admin/stock/nouveau', { name: `Pistaches ${uid}`, unit: 'KG', minimumThreshold: '1', unitPrice: '42.5',
  supplier: 'Épicerie du marché', initialQuantity: '3' });
const pist = (await call('GET', `/ingredients?q=${encodeURIComponent('Pistaches ' + uid)}`)).body.content[0];
check('(admin) nouvel ingrédient avec quantité initiale', res.status === 302 && res.location.startsWith('/admin/stock?q=')
  && Number(pist?.quantityInStock) === 3, `${res.location} ${res.msg}`);
res = await send(S, '/admin/stock/mouvements', { ingredientId: pist.id, type: 'ENTREE', quantity: '2.5', reason: 'Livraison fournisseur', back: '/admin/stock' });
check('(personnel) entrée de stock', res.location === '/admin/stock' && res.msg.includes('Entrée de 2,5 kg') && await stockOf(pist.id) === 5.5, res.msg);
res = await send(S, '/admin/stock/mouvements', { ingredientId: pist.id, type: 'SORTIE', quantity: '50', back: '/admin/stock/mouvements' });
check('sortie supérieure au stock refusée', res.msg.includes('Stock insuffisant') && await stockOf(pist.id) === 5.5, res.msg);
res = await send(S, '/admin/stock/mouvements', { ingredientId: pist.id, type: 'SORTIE', quantity: '', back: '/admin/stock' });
check('quantité manquante -> message et champ en erreur', res.msg.includes('Vérifiez') && res.page.includes('is-invalid'), res.msg);
res = await send(A, `/admin/stock/${pist.id}/modifier`, { name: `Pistaches ${uid}`, unit: 'KG', minimumThreshold: '10', unitPrice: '42.5', supplier: '' });
r = await S.request('GET', '/admin/stock?alerte=true');
check('seuil relevé : l\'ingrédient passe « À commander »', res.status === 302 && r.text.includes(`Pistaches ${uid}`));
r = await S.request('GET', `/admin/stock/mouvements?ingredient=${pist.id}`);
check('historique filtré par ingrédient', r.text.includes('Livraison fournisseur') && r.text.includes('+2,5 kg'));

console.log('\n== Gestion : carte et recettes');
res = await send(A, '/admin/carte/categories/nouvelle', { name: `Douceurs ${uid}`, description: 'Pâtisseries maison', displayOrder: '20' });
const sweets = (await call('GET', '/categories')).body.find(c => c.name === `Douceurs ${uid}`);
check('(admin) nouvelle catégorie', res.status === 302 && !!sweets && res.msg.includes(`Douceurs ${uid}`), res.msg);
const dishData = new FormData();
for (const [k, v] of Object.entries({ _csrf: A.csrf, name: `Baklawa ${uid}`, description: 'Pistaches et miel', price: '6.5',
  preparationTime: '5', categoryId: String(sweets.id), available: 'true', _available: 'on', _featured: 'on', imageUrl: '' })) dishData.append(k, v);
if (process.argv[2]) dishData.append('photo', new Blob([readFileSync(process.argv[2])], { type: 'image/jpeg' }), 'baklawa.jpg');
r = await A.request('POST', '/admin/carte/plats/nouveau', { multipart: dishData });
const baklawaId = idIn(r.location, /\/plats\/(\d+)\/modifier/);
let baklawa = (await call('GET', `/dishes/${baklawaId}`)).body;
check('(admin) nouveau plat' + (process.argv[2] ? ' avec photo' : ''), r.status === 302 && baklawa?.name === `Baklawa ${uid}`
  && (!process.argv[2] || /^\/uploads\//.test(baklawa.imageUrl || '')), `${r.status} ${r.location} ${baklawa?.imageUrl}`);
const wrongPhoto = new FormData();
for (const [k, v] of Object.entries({ _csrf: A.csrf, name: `Baklawa ${uid}`, description: 'Pistaches et miel', price: '7',
  preparationTime: '5', categoryId: String(sweets.id), available: 'true', _available: 'on', _featured: 'on', imageUrl: baklawa.imageUrl || '' })) wrongPhoto.append(k, v);
wrongPhoto.append('photo', new Blob(['pas une image'], { type: 'text/plain' }), 'notes.txt');
r = await A.request('POST', `/admin/carte/plats/${baklawaId}/modifier`, { multipart: wrongPhoto });
page = await A.request('GET', r.location);
check('fichier qui n\'est pas une image : fiche enregistrée, photo refusée avec un message', Number((await call('GET', `/dishes/${baklawaId}`)).body.price) === 7
  && /photo/i.test(flashOf(page.text)), flashOf(page.text));
res = await send(A, `/admin/carte/plats/${baklawaId}/recette`, { 'lines[0].ingredientId': pist.id, 'lines[0].quantity': '0.05',
  'lines[1].ingredientId': '', 'lines[1].quantity': '' });
const bakRecipe = (await call('GET', `/dishes/${baklawaId}/ingredients`)).body;
check('(admin) recette enregistrée', res.location.endsWith('/recette') && bakRecipe.length === 1 && Number(bakRecipe[0].quantity) === 0.05, JSON.stringify(bakRecipe));
res = await send(A, `/admin/carte/plats/${baklawaId}/recette`, { 'lines[0].ingredientId': pist.id, 'lines[0].quantity': '' });
check('ligne de recette sans quantité refusée', res.status === 200 && res.page.includes('is-invalid'));
r = await S.request('POST', `/admin/carte/plats/${baklawaId}/recette`, { form: { _csrf: S.csrf, 'lines[0].ingredientId': pist.id, 'lines[0].quantity': '1' } });
check('(personnel) modifier une recette -> 403', r.status === 403, `${r.status}`);
res = await send(S, `/admin/carte/plats/${baklawaId}/disponibilite`, { available: 'false', back: '/admin/carte/plats' });
check('(personnel) plat rendu indisponible', (await call('GET', `/dishes/${baklawaId}`)).body.available === false, res.msg);
res = await send(A, `/admin/carte/categories/${sweets.id}/supprimer`);
check('catégorie avec des plats : choisir où les déplacer', res.msg.includes('choisissez la catégorie'), res.msg);
const desserts = (await call('GET', '/categories')).body.find(c => c.name === 'Desserts');
res = await send(A, `/admin/carte/categories/${sweets.id}/supprimer`, { reassignTo: String(desserts.id) });
check('catégorie supprimée, plat déplacé', (await call('GET', `/dishes/${baklawaId}`)).body.categoryId === desserts.id, res.msg);
res = await send(A, `/admin/stock/${pist.id}/supprimer`);
check('ingrédient utilisé dans une recette : suppression refusée', res.msg.includes('1 recette :'), res.msg);
res = await send(A, `/admin/carte/plats/${baklawaId}/supprimer`);
check('(admin) plat jamais commandé supprimé', (await call('GET', `/dishes/${baklawaId}`)).status === 404, res.msg);
res = await send(A, `/admin/stock/${pist.id}/supprimer`);
check('(admin) ingrédient supprimé', (await call('GET', `/ingredients/${pist.id}`)).status === 404, res.msg);

console.log('\n== Gestion : clients, réservations et tables');
const mehdiPhone = `+216 22 ${uid.slice(0, 3)} ${uid.slice(3)}`;
res = await send(S, '/admin/clients/nouveau', { firstName: 'Mehdi', lastName: `Comptoir${uid}`, phone: mehdiPhone, email: '', address: 'La Marsa' });
const mehdiId = idIn(res.location, /\/admin\/clients\/(\d+)/);
check('(personnel) nouvelle fiche client -> fiche', res.status === 302 && mehdiId > 0 && res.page.includes(`Comptoir${uid}`), res.msg);
r = await S.request('GET', `/admin/reservations/nouvelle?client=${mehdiId}`);
check('réservation pré-remplie depuis la fiche client', r.text.includes(`Comptoir${uid}`) && r.text.includes(mehdiPhone));
r = await S.request('GET', `/admin/commandes/nouvelle?client=${mehdiId}`);
check('commande pré-remplie avec le client', new RegExp(`value="${mehdiId}" selected`).test(r.text));
res = await send(S, '/admin/reservations/nouvelle', { firstName: 'Mehdi', lastName: `Comptoir${uid}`, phone: mehdiPhone, email: `mehdi${uid}@example.com`,
  date: tomorrow, time: '19:30', partySize: '4', comment: '', tableId: '' });
const mehdiRes = (await call('GET', `/reservations?q=Comptoir${uid}`)).body.content[0];
check('(personnel) réservation saisie -> liste du jour concerné', res.location === `/admin/reservations?du=${tomorrow}` && mehdiRes?.partySize === 4, `${res.location} ${res.msg}`);
res = await send(S, `/admin/reservations/${mehdiRes.id}/confirmer`, { back: `/admin/reservations?du=${tomorrow}` });
check('réservation confirmée', (await call('GET', `/reservations/${mehdiRes.id}`)).body.status === 'CONFIRMEE', res.msg);
res = await send(S, `/admin/reservations/${mehdiRes.id}/annuler`, { back: '/admin/reservations' });
check('réservation annulée', (await call('GET', `/reservations/${mehdiRes.id}`)).body.status === 'ANNULEE', res.msg);
r = await S.request('GET', `/admin/reservations/${mehdiRes.id}/modifier`);
check('réservation annulée : modification impossible', r.status === 302, `${r.status}`);
res = await send(A, `/admin/clients/${mehdiId}/supprimer`);
check('client avec une réservation : suppression refusée', res.msg.includes('1 réservation :'), res.msg);
r = await S.request('POST', `/admin/clients/${mehdiId}/supprimer`, { form: { _csrf: S.csrf } });
check('(personnel) suppression d\'un client -> 403', r.status === 403, `${r.status}`);
await send(A, `/admin/reservations/${mehdiRes.id}/supprimer`, { back: '/admin/reservations' });
res = await send(A, `/admin/clients/${mehdiId}/supprimer`);
check('(admin) client sans historique supprimé', res.location === '/admin/clients' && (await call('GET', `/customers/${mehdiId}`)).status === 404, res.msg);
const table1 = (await call('GET', '/tables/1')).body;
res = await send(S, '/admin/tables/1/etat', { status: 'HORS_SERVICE', back: 'https://exemple.com/admin' });
check('(personnel) état de table modifié, retour externe refusé', (await call('GET', '/tables/1')).body.status === 'HORS_SERVICE'
  && !res.location.includes('exemple.com'), res.location);
await send(S, '/admin/tables/1/etat', { status: table1.status, back: '//exemple.com' });
check('état de la table rétabli', (await call('GET', '/tables/1')).body.status === table1.status);
r = await S.request('GET', `/admin/tables?date=${tomorrow}&heure=20:00&personnes=2`);
check('recherche de tables libres', r.status === 200 && /table(s)? libre/i.test(r.text));

console.log('\n== Gestion : messages');
const inboxVisitor = new Browser();
page = await inboxVisitor.request('GET', '/contact');
await inboxVisitor.request('POST', '/contact', { form: { _csrf: hiddenCsrf(page.text), fullName: 'Ines Test', email: `ines${uid}@example.com`,
  phone: '', subject: 'Réservation de groupe ou événement', message: `Bonjour, avez-vous un menu sans gluten ? ${uid}` } });
const inesMsg = (await call('GET', '/contact-messages?handled=false&size=100', undefined, {}, STAFF)).body.content.find(m => m.message.includes(uid));
r = await S.request('GET', '/admin/messages');
check('message reçu dans « À traiter » avec lien de réponse', !!inesMsg && r.text.includes(`ines${uid}@example.com`)
  && r.text.includes(`mailto:ines${uid}@example.com?subject=Re%20%3A%20R%C3%A9servation%20de%20groupe`));
res = await send(S, `/admin/messages/${inesMsg.id}/traite`, { handled: 'true', back: '/admin/messages' });
check('marqué traité : sort de la liste « À traiter »', res.msg.includes('traité') && !res.page.includes(`ines${uid}@example.com`), res.msg);
r = await S.request('POST', `/admin/messages/${inesMsg.id}/supprimer`, { form: { _csrf: S.csrf } });
check('(personnel) suppression d\'un message -> 403', r.status === 403, `${r.status}`);
res = await send(A, `/admin/messages/${inesMsg.id}/supprimer`, { back: '/admin/messages?filtre=tous' });
check('(admin) message supprimé', res.msg.includes('supprimé') && !res.page.includes(`ines${uid}@example.com`), res.msg);

console.log('\n== Gestion : comptes utilisateurs (administrateur)');
const waiterForm = { username: `serveur${uid}`, password: 'Service2026', fullName: 'Rami Serveur', email: `rami${uid}@koulwakel.tn`,
  _roles: 'on', enabled: 'true', _enabled: 'on', customerId: '', deliveryPersonId: '' };
res = await send(A, '/admin/utilisateurs/nouveau', { ...waiterForm, roles: 'CUSTOMER' });
check('compte client sans fiche : message sous la liste des fiches', res.status === 200 && res.page.includes('Choisissez la fiche client'));
res = await send(A, '/admin/utilisateurs/nouveau', { ...waiterForm, roles: 'STAFF', password: 'court' });
check('mot de passe trop faible refusé', res.status === 200 && res.page.includes('is-invalid'));
res = await send(A, '/admin/utilisateurs/nouveau', { ...waiterForm, roles: 'STAFF' });
const waiter = (await call('GET', `/users?q=serveur${uid}`)).body.content[0];
check('(admin) compte du personnel créé', res.location === '/admin/utilisateurs' && JSON.stringify(waiter?.roles) === '["STAFF"]', res.msg);
check('le nouveau membre se connecte -> /admin', (await webLogin([`serveur${uid}`, 'Service2026'])).response.location.endsWith('/admin'));
res = await send(A, `/admin/utilisateurs/${waiter.id}/mot-de-passe`, { newPassword: 'Nouveau2026' });
check('mot de passe réinitialisé', res.msg.includes('Nouveau mot de passe enregistré')
  && (await webLogin([`serveur${uid}`, 'Nouveau2026'])).response.location.endsWith('/admin'), res.msg);
res = await send(A, `/admin/utilisateurs/${waiter.id}/modifier`, { fullName: 'Rami Serveur', email: `rami${uid}@koulwakel.tn`,
  roles: 'STAFF', _roles: 'on', _enabled: 'on' });
check('compte bloqué (case décochée) : connexion refusée', (await call('GET', `/users/${waiter.id}`)).body.enabled === false
  && (await webLogin([`serveur${uid}`, 'Nouveau2026'])).response.location.includes('/connexion?disabled'), res.msg);
const adminSelf = (await call('GET', '/me')).body;
res = await send(A, `/admin/utilisateurs/${adminSelf.id}/supprimer`);
check('l\'administrateur ne peut pas supprimer son propre compte', res.msg.includes('propre compte'), res.msg);
res = await send(A, `/admin/utilisateurs/${waiter.id}/supprimer`);
check('(admin) compte supprimé', res.msg.includes('supprimé') && (await call('GET', `/users/${waiter.id}`)).status === 404, res.msg);

// ---------------------------------------------------------------- 10. Espace livreur sur le site (Sprint 7)
console.log('\n== Livreur : boutons de la page « Mon compte »');
const courierId = (await call('GET', '/me', undefined, {}, COURIER)).body.deliveryPersonId;
for (const d of (await call('GET', '/me/deliveries?active=true', undefined, {}, COURIER)).body.content) {
  // Courses laissées par une exécution précédente : terminées pour repartir d'un livreur libre
  if (d.status === 'ASSIGNEE' && d.orderStatus !== 'PRETE') { await call('PATCH', `/me/deliveries/${d.id}/fail`, undefined, {}, COURIER); continue; }
  if (d.status === 'ASSIGNEE') await call('PATCH', `/me/deliveries/${d.id}/start`, undefined, {}, COURIER);
  await call('PATCH', `/me/deliveries/${d.id}/complete`, undefined, {}, COURIER);
}
const courier = await webLogin(COURIER);
const L = courier.browser;
L.csrf = hiddenCsrf((await L.request('GET', '/compte')).text);
res = await send(L, '/livreur/disponibilite', { available: 'true' });
check('« Je suis disponible » -> retour sur /compte avec message', res.location === '/compte' && res.msg.includes('disponible'), res.msg);
const runDish = (await call('GET', '/dishes?available=true&size=1')).body.content[0];
async function courierRun(courierToAssign, ready = true) {
  const order = (await call('POST', '/orders', { type: 'LIVRAISON', paymentMethod: 'A_LA_LIVRAISON',
    customer: { firstName: 'Nadia', lastName: `Course${uid}`, phone: '+216 22 100 200' }, items: [{ dishId: runDish.id, quantity: 1 }],
    delivery: { address: `14 rue de Marseille, Tunis ${uid}`, contactPhone: '+216 22 100 200', instructions: '2e étage' } }, {}, STAFF)).body;
  for (const status of ready ? ['CONFIRMEE', 'EN_PREPARATION', 'PRETE'] : ['CONFIRMEE']) {
    await call('PATCH', `/orders/${order.id}/status`, { status }, {}, STAFF);
  }
  await call('PUT', `/deliveries/${order.delivery.id}/assign`, { deliveryPersonId: courierToAssign }, {}, STAFF);
  return order;
}
let run = await courierRun(courierId, false);
r = await L.request('GET', '/compte');
check('commande en cuisine : « En cuisine », pas de bouton « Je pars »', r.text.includes(run.orderNumber)
  && r.text.includes('En cuisine, pas encore prête') && !r.text.includes('Je pars'));
res = await send(L, `/livreur/livraisons/${run.delivery.id}/depart`);
check('départ forcé avant la fin de la cuisine : refusé', res.msg.length > 0 && (await orderState(run.id)).delivery.status === 'ASSIGNEE', res.msg);
for (const status of ['EN_PREPARATION', 'PRETE']) await call('PATCH', `/orders/${run.id}/status`, { status }, {}, STAFF);
r = await L.request('GET', '/compte');
check('commande prête : bouton « Je pars », montant à encaisser, consignes', r.text.includes('Je pars') && r.text.includes('À encaisser')
  && r.text.includes('2e étage'));
res = await send(L, `/livreur/livraisons/${run.delivery.id}/depart`);
check('« Je pars » -> livraison en cours', res.msg.includes(`Départ enregistré pour la commande ${run.orderNumber}`)
  && (await orderState(run.id)).status === 'EN_LIVRAISON', res.msg);
res = await send(L, '/livreur/disponibilite', { available: 'true' });
check('« disponible » refusé pendant une course', res.msg.includes('livraison en cours'), res.msg);
res = await send(L, `/livreur/livraisons/${run.delivery.id}/livree`);
let runState = await orderState(run.id);
check('« Livrée » -> commande livrée et payée', res.msg.includes('est livrée') && runState.status === 'LIVREE' && runState.paid === true, res.msg);
check('le livreur redevient disponible', (await call('GET', `/delivery-persons/${courierId}`)).body.available === true);
run = await courierRun(courierId);
await send(L, `/livreur/livraisons/${run.delivery.id}/depart`);
res = await send(L, `/livreur/livraisons/${run.delivery.id}/echec`, { reason: 'Client absent' });
runState = await orderState(run.id);
check('« Problème » -> échec enregistré, commande annulée avec le motif', res.msg.includes('Échec enregistré')
  && runState.status === 'ANNULEE' && runState.notes.includes('Client absent') && runState.delivery.status === 'ECHOUEE', res.msg);
const otherCourier = (await call('GET', '/delivery-persons/available')).body.find(p => p.id !== courierId);
if (otherCourier) {
  run = await courierRun(otherCourier.id);
  res = await send(L, `/livreur/livraisons/${run.delivery.id}/depart`);
  check('la livraison d\'un autre livreur est refusée', res.msg.includes('introuvable parmi vos livraisons')
    && (await orderState(run.id)).delivery.status === 'ASSIGNEE', res.msg);
  await call('PATCH', `/deliveries/${run.delivery.id}/start`, undefined, {}, STAFF);
  await call('PATCH', `/deliveries/${run.delivery.id}/complete`, undefined, {}, STAFF);
}
res = await send(L, '/livreur/disponibilite', { available: 'false' });
check('« Me mettre en pause » -> indisponible, bouton pour revenir', res.msg.includes('indisponible')
  && res.page.includes('Je suis disponible'), res.msg);
await send(L, '/livreur/disponibilite', { available: 'true' });
r = await L.request('POST', '/livreur/disponibilite', { form: { available: 'false' } });
check('bouton du livreur sans jeton CSRF -> 403', r.status === 403, `${r.status}`);
const clientWeb = await webLogin(CLIENT);
const clientCsrf = hiddenCsrf((await clientWeb.browser.request('GET', '/compte')).text);
r = await clientWeb.browser.request('POST', '/livreur/disponibilite', { form: { available: 'false', _csrf: clientCsrf } });
check('un client ne peut pas utiliser les boutons du livreur (403)', r.status === 403, `${r.status}`);

console.log(`\nRésultat : ${passed} OK, ${failed} échec(s)`);
if (failed) { console.log('Échecs :\n - ' + failures.join('\n - ')); process.exit(1); }
