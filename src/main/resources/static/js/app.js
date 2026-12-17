/* Comportements communs aux pages du site.
 * Amélioration progressive : chaque formulaire fonctionne aussi sans JavaScript (envoi classique),
 * le script ajoute les mises à jour sans rechargement, les confirmations et les petites aides de saisie. */
(function () {
    'use strict';

    var app = window.app = window.app || {};

    // ------------------------------------------------------------------ Outils

    /** En-têtes CSRF (balises meta du layout) à joindre aux appels fetch() qui modifient des données. */
    app.csrfHeaders = function () {
        var token = document.querySelector('meta[name="_csrf"]');
        var header = document.querySelector('meta[name="_csrf_header"]');
        var headers = {};
        if (token && header) {
            headers[header.getAttribute('content')] = token.getAttribute('content');
        }
        return headers;
    };

    var moneyFormat = new Intl.NumberFormat('fr-FR', {minimumFractionDigits: 2, maximumFractionDigits: 2});

    /** Même rendu que ViewFormatter.money côté serveur : « 1 234,50 DT ». */
    app.money = function (value) {
        return moneyFormat.format(Number(value || 0)).replace(/ /g, ' ') + ' DT';
    };

    /** Même rendu que ViewFormatter.minutes : « 25 min » ou « 1 h 10 ». */
    app.minutes = function (minutes) {
        if (minutes < 60) {
            return minutes + ' min';
        }
        var rest = minutes % 60;
        return Math.floor(minutes / 60) + ' h' + (rest === 0 ? '' : ' ' + (rest < 10 ? '0' : '') + rest);
    };

    function escapeHtml(text) {
        return String(text == null ? '' : text).replace(/[&<>"']/g, function (c) {
            return {'&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;'}[c];
        });
    }

    /** Petite notification en bas d'écran ; options : {error: true, link: {href, label}}. */
    app.toast = function (message, options) {
        options = options || {};
        var stack = document.querySelector('.lt-toasts');
        if (!stack) {
            stack = document.createElement('div');
            stack.className = 'lt-toasts';
            stack.setAttribute('aria-live', 'polite');
            document.body.appendChild(stack);
        }
        var toast = document.createElement('div');
        toast.className = 'lt-toast' + (options.error ? ' is-error' : '');
        toast.setAttribute('role', options.error ? 'alert' : 'status');
        toast.innerHTML = '<i class="fa-solid ' + (options.error ? 'fa-triangle-exclamation' : 'fa-circle-check') + '"></i>'
            + '<div class="flex-grow-1">' + escapeHtml(message) + '</div>'
            + (options.link ? '<a href="' + escapeHtml(options.link.href) + '">' + escapeHtml(options.link.label) + '</a>' : '');
        stack.appendChild(toast);
        setTimeout(function () {
            toast.remove();
        }, options.error ? 6000 : 4000);
    };

    /** POST d'un formulaire en AJAX (en-tête X-Requested-With : le serveur répond en JSON). */
    function postForm(form, extra) {
        var body = new URLSearchParams(new FormData(form));
        if (extra) {
            Object.keys(extra).forEach(function (key) {
                body.set(key, extra[key]);
            });
        }
        var headers = app.csrfHeaders();
        headers['X-Requested-With'] = 'XMLHttpRequest';
        headers['Accept'] = 'application/json';
        return fetch(form.action, {method: 'POST', body: body, headers: headers, credentials: 'same-origin'})
            .then(function (response) {
                return response.json().catch(function () {
                    return {message: 'Une erreur est survenue, réessayez.'};
                }).then(function (data) {
                    return {ok: response.ok, data: data};
                });
            });
    }

    // --------------------------------------------------------- Mot de passe

    document.querySelectorAll('[data-toggle-password]').forEach(function (button) {
        button.addEventListener('click', function () {
            var input = document.getElementById(button.getAttribute('data-toggle-password'));
            if (!input) {
                return;
            }
            var show = input.type === 'password';
            input.type = show ? 'text' : 'password';
            button.setAttribute('aria-label', show ? 'Masquer le mot de passe' : 'Afficher le mot de passe');
            var icon = button.querySelector('i');
            if (icon) {
                icon.classList.toggle('fa-eye', !show);
                icon.classList.toggle('fa-eye-slash', show);
            }
        });
    });

    // ------------------------------------------------- Confirmation (modale)

    var confirmModal = null;

    function askConfirmation(message, onConfirm) {
        if (!window.bootstrap || !window.bootstrap.Modal) {
            if (window.confirm(message)) {
                onConfirm();
            }
            return;
        }
        if (!confirmModal) {
            var element = document.createElement('div');
            element.className = 'modal fade lt-confirm-modal';
            element.tabIndex = -1;
            element.setAttribute('aria-hidden', 'true');
            element.innerHTML = '<div class="modal-dialog modal-dialog-centered"><div class="modal-content">'
                + '<div class="modal-body text-center p-4">'
                + '<span class="modal-icon mb-3"><i class="fa-solid fa-triangle-exclamation"></i></span>'
                + '<h2 class="h5 mb-2">Confirmation</h2><p class="mb-0" data-confirm-message></p></div>'
                + '<div class="modal-footer justify-content-center border-0 pt-0 pb-4">'
                + '<button type="button" class="btn btn-lt-outline" data-bs-dismiss="modal">Non, revenir</button>'
                + '<button type="button" class="btn btn-danger" data-confirm-ok>Oui, confirmer</button>'
                + '</div></div></div>';
            document.body.appendChild(element);
            confirmModal = {element: element, modal: new window.bootstrap.Modal(element), action: null};
            element.querySelector('[data-confirm-ok]').addEventListener('click', function () {
                var action = confirmModal.action;
                confirmModal.action = null;
                confirmModal.modal.hide();
                if (action) {
                    action();
                }
            });
        }
        confirmModal.element.querySelector('[data-confirm-message]').textContent = message;
        confirmModal.action = onConfirm;
        confirmModal.modal.show();
    }

    app.confirm = askConfirmation;

    document.querySelectorAll('form[data-confirm]').forEach(function (form) {
        form.addEventListener('submit', function (event) {
            event.preventDefault();
            askConfirmation(form.getAttribute('data-confirm'), function () {
                HTMLFormElement.prototype.submit.call(form);
            });
        });
    });

    // --------------------------------------------- Envoi automatique (filtres)

    document.querySelectorAll('[data-submit-on-change]').forEach(function (field) {
        field.addEventListener('change', function () {
            if (field.form) {
                field.form.requestSubmit ? field.form.requestSubmit() : field.form.submit();
            }
        });
    });

    // ------------------------------------------------- Sélecteurs de quantité

    document.querySelectorAll('[data-qty]').forEach(function (box) {
        var input = box.querySelector('input');
        box.querySelectorAll('[data-qty-step]').forEach(function (button) {
            button.addEventListener('click', function () {
                var min = Number(input.min || 0);
                var max = Number(input.max || 99);
                var value = Math.min(max, Math.max(min, (Number(input.value) || 0) + Number(button.getAttribute('data-qty-step'))));
                if (String(value) !== input.value) {
                    input.value = value;
                    input.dispatchEvent(new Event('change', {bubbles: true}));
                }
            });
        });
    });

    // --------------------------------------------------------------- Panier

    function updateCartCount(count) {
        document.querySelectorAll('[data-cart-count]').forEach(function (badge) {
            badge.textContent = count;
            badge.classList.toggle('d-none', count === 0);
            badge.classList.remove('lt-bump');
            void badge.offsetWidth; // relance l'animation
            badge.classList.add('lt-bump');
        });
    }

    // Ajout au panier depuis la carte, la fiche plat ou l'accueil
    document.querySelectorAll('form[data-cart-form]').forEach(function (form) {
        form.addEventListener('submit', function (event) {
            event.preventDefault();
            var button = form.querySelector('[type="submit"]');
            if (button) {
                button.disabled = true;
            }
            postForm(form).then(function (result) {
                if (result.data.cart) {
                    updateCartCount(result.data.cart.itemCount);
                }
                app.toast(result.data.message, result.ok
                    ? {link: {href: form.getAttribute('data-cart-url') || '/panier', label: 'Voir le panier'}}
                    : {error: true});
            }).catch(function () {
                HTMLFormElement.prototype.submit.call(form); // repli : envoi classique
            }).finally(function () {
                if (button) {
                    button.disabled = false;
                }
            });
        });
    });

    // Page panier : quantités et suppressions sans rechargement
    var cartPage = document.querySelector('[data-cart-page]');

    function renderCart(cart) {
        if (!cartPage) {
            return;
        }
        updateCartCount(cart.itemCount);
        if (!cart.lines.length) {
            window.location.reload(); // affiche l'état « panier vide »
            return;
        }
        var present = {};
        cart.lines.forEach(function (line) {
            present[line.dishId] = true;
            var row = cartPage.querySelector('[data-line="' + line.dishId + '"]');
            if (!row) {
                return;
            }
            var total = row.querySelector('[data-line-total]');
            if (total) {
                total.textContent = app.money(line.lineTotal);
            }
            var input = row.querySelector('input[name="quantity"]');
            if (input && document.activeElement !== input) {
                input.value = line.quantity;
            }
        });
        cartPage.querySelectorAll('[data-line]').forEach(function (row) {
            if (!present[row.getAttribute('data-line')]) {
                row.remove();
            }
        });
        var set = function (selector, text) {
            var element = cartPage.querySelector(selector);
            if (element) {
                element.textContent = text;
            }
        };
        set('[data-cart-subtotal]', app.money(cart.subtotal));
        set('[data-cart-total]', app.money(cart.subtotal));
        set('[data-cart-prep]', app.minutes(cart.preparationTime));
        set('[data-cart-items]', '(' + cart.itemCount + ' ' + (cart.itemCount > 1 ? 'portions' : 'portion') + ')');
        var alert = cartPage.querySelector('[data-unavailable-alert]');
        if (alert) {
            alert.classList.toggle('d-none', !cart.hasUnavailable);
        }
        var checkout = cartPage.querySelector('[data-checkout-button]');
        if (checkout) {
            checkout.classList.toggle('disabled', cart.hasUnavailable);
            if (cart.hasUnavailable) {
                checkout.setAttribute('aria-disabled', 'true');
            } else {
                checkout.removeAttribute('aria-disabled');
            }
        }
    }

    function sendCartForm(form, row) {
        if (row) {
            row.classList.add('lt-loading');
        }
        postForm(form).then(function (result) {
            if (result.data.cart) {
                renderCart(result.data.cart);
            }
            if (!result.ok) {
                app.toast(result.data.message, {error: true});
            }
        }).catch(function () {
            HTMLFormElement.prototype.submit.call(form);
        }).finally(function () {
            if (row) {
                row.classList.remove('lt-loading');
            }
        });
    }

    if (cartPage) {
        cartPage.querySelectorAll('form[data-cart-update]').forEach(function (form) {
            var timer = null;
            var input = form.querySelector('input[name="quantity"]');
            form.addEventListener('submit', function (event) {
                event.preventDefault();
                sendCartForm(form, form.closest('[data-line]'));
            });
            input.addEventListener('change', function () {
                clearTimeout(timer);
                timer = setTimeout(function () {
                    sendCartForm(form, form.closest('[data-line]'));
                }, 350);
            });
        });
        cartPage.querySelectorAll('form[data-cart-remove]').forEach(function (form) {
            form.addEventListener('submit', function (event) {
                event.preventDefault();
                sendCartForm(form, form.closest('[data-line]'));
            });
        });
    }

    // ------------------------------------------------- Validation de commande

    var checkout = document.querySelector('form[data-checkout]');
    if (checkout) {
        var applyType = function () {
            var checked = checkout.querySelector('[data-order-type]:checked');
            var type = checked ? checked.value : null;
            checkout.querySelectorAll('[data-type-section]').forEach(function (section) {
                section.classList.toggle('d-none', section.getAttribute('data-type-section') !== type);
            });
            var delivery = type === 'LIVRAISON';
            var row = checkout.querySelector('[data-delivery-row]');
            if (row) {
                row.classList.toggle('d-none', !delivery);
            }
            var total = checkout.querySelector('[data-checkout-total]');
            if (total) {
                total.textContent = app.money(checkout.getAttribute(delivery ? 'data-delivery-total' : 'data-subtotal'));
            }
            var payment = checkout.querySelector('[data-payment-label]');
            if (payment) {
                payment.textContent = delivery
                    ? 'Paiement à la livraison (espèces ou carte), aucun paiement en ligne.'
                    : 'Paiement sur place (espèces ou carte), aucun paiement en ligne.';
            }
        };
        checkout.querySelectorAll('[data-order-type]').forEach(function (radio) {
            radio.addEventListener('change', applyType);
        });
        applyType();
    }

    // ------------------------------------------- Réservation : disponibilités

    var reservation = document.querySelector('form[data-reservation]');
    if (reservation) {
        var result = reservation.querySelector('[data-availability-result]');
        var field = function (name) {
            return reservation.querySelector('[name="' + name + '"]');
        };
        var lastQuery = null;

        var renderTables = function (tables) {
            var selected = (reservation.querySelector('input[name="tableId"]:checked') || {}).value || '';
            if (!tables.length) {
                result.innerHTML = '<div class="alert alert-warning lt-alert mb-0"><i class="fa-regular fa-calendar-xmark me-2"></i>'
                    + 'Aucune table libre pour ce créneau : essayez un autre horaire ou une autre date.</div>';
                return;
            }
            var html = '<p class="text-success fw-semibold mb-3"><i class="fa-solid fa-circle-check me-1"></i>'
                + tables.length + (tables.length > 1 ? ' tables libres' : ' table libre') + ' pour ce créneau.</p><div class="row g-2">'
                + '<div class="col-6 col-sm-4 col-md-3"><label class="lt-choice lt-choice-table">'
                + '<input type="radio" name="tableId" value=""' + (selected === '' ? ' checked' : '') + '>'
                + '<span class="lt-choice-body"><strong><i class="fa-solid fa-wand-magic-sparkles"></i></strong>'
                + '<small>Attribution automatique</small></span></label></div>';
            var stillFree = false;
            tables.forEach(function (table) {
                var isSelected = String(table.id) === selected;
                stillFree = stillFree || isSelected;
                html += '<div class="col-6 col-sm-4 col-md-3"><label class="lt-choice lt-choice-table">'
                    + '<input type="radio" name="tableId" value="' + escapeHtml(table.id) + '"' + (isSelected ? ' checked' : '') + '>'
                    + '<span class="lt-choice-body"><strong>Table ' + escapeHtml(table.number) + '</strong>'
                    + '<small>' + escapeHtml(table.capacity) + ' places</small>'
                    + (table.location ? '<small>' + escapeHtml(table.location) + '</small>' : '')
                    + '</span></label></div>';
            });
            result.innerHTML = html + '</div>';
            if (selected && !stillFree) {
                result.querySelector('input[value=""]').checked = true;
            }
        };

        var showMessage = function (message, level) {
            result.innerHTML = '<div class="alert alert-' + level + ' lt-alert mb-0">'
                + '<i class="fa-solid fa-triangle-exclamation me-2"></i>' + escapeHtml(message) + '</div>';
        };

        var checkAvailability = function (force) {
            var date = field('date').value;
            var time = field('time').value;
            var size = field('partySize').value;
            if (!date || !time || !size) {
                if (force) {
                    showMessage('Choisissez une date, une heure et le nombre de personnes.', 'warning');
                }
                return;
            }
            var query = 'date=' + encodeURIComponent(date) + '&time=' + encodeURIComponent(time)
                + '&partySize=' + encodeURIComponent(size);
            if (query === lastQuery && !force) {
                return;
            }
            lastQuery = query;
            result.classList.add('lt-loading');
            fetch(reservation.getAttribute('data-availability-url') + '?' + query, {headers: {'Accept': 'application/json'}})
                .then(function (response) {
                    return response.json().then(function (data) {
                        if (!response.ok) {
                            var detail = data && data.fieldErrors ? Object.values(data.fieldErrors)[0] : null;
                            throw new Error(detail || (data && data.message) || 'Créneau invalide.');
                        }
                        return data;
                    });
                })
                .then(renderTables)
                .catch(function (error) {
                    lastQuery = null;
                    showMessage(error.message, 'warning');
                })
                .finally(function () {
                    result.classList.remove('lt-loading');
                });
        };

        var button = reservation.querySelector('[data-check-availability]');
        if (button) {
            button.addEventListener('click', function (event) {
                event.preventDefault();
                checkAvailability(true);
            });
        }
        reservation.querySelectorAll('[data-slot-field]').forEach(function (input) {
            input.addEventListener('change', function () {
                checkAvailability(false);
            });
        });
    }

    // ------------------------------------------ Suivi de commande en direct

    var tracked = document.querySelector('[data-order-poll]');
    if (tracked) {
        var url = tracked.getAttribute('data-order-poll');
        var known = tracked.getAttribute('data-order-status');
        var poll = setInterval(function () {
            if (document.hidden) {
                return;
            }
            fetch(url, {headers: {'Accept': 'application/json'}, credentials: 'same-origin'})
                .then(function (response) {
                    if (!response.ok) {
                        throw new Error('stop');
                    }
                    return response.json();
                })
                .then(function (order) {
                    if (order.status !== known) {
                        clearInterval(poll);
                        window.location.reload();
                    }
                })
                .catch(function () {
                    clearInterval(poll);
                });
        }, 20000);
    }

    // ---------------------------------------------- Compteur de caractères

    document.querySelectorAll('textarea[data-char-count]').forEach(function (area) {
        var hint = area.parentElement.querySelector('.form-text');
        if (!hint) {
            return;
        }
        var max = Number(area.getAttribute('maxlength') || 0);
        var update = function () {
            hint.textContent = area.value.length + ' / ' + max + ' caractères (10 minimum).';
        };
        area.addEventListener('input', update);
        update();
    });
})();
