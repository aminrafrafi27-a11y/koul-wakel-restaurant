/* Espace de gestion : graphiques (Chart.js chargé à la demande), file des commandes rafraîchie automatiquement,
 * délais d'attente, aides de saisie des formulaires. Tout fonctionne aussi sans JavaScript, sauf le dessin
 * des graphiques (les chiffres restent lisibles dans les tableaux de la page). */
(function () {
    'use strict';

    var app = window.app || {};
    var CHART_JS = 'https://cdn.jsdelivr.net/npm/chart.js@4.4.1/dist/chart.umd.min.js';

    var integer = new Intl.NumberFormat('fr-FR', {maximumFractionDigits: 0});

    function money(value) {
        return app.money ? app.money(value) : integer.format(value) + ' DT';
    }

    function shortMoney(value) {
        return integer.format(value).replace(/ | /g, ' ') + ' DT';
    }

    // ------------------------------------------------------------- Graphiques

    var charts = document.querySelectorAll('canvas[data-chart]');

    function loadChartJs(callback) {
        if (window.Chart) {
            callback();
            return;
        }
        var script = document.createElement('script');
        script.src = CHART_JS;
        script.onload = callback;
        script.onerror = function () {
            charts.forEach(function (canvas) {
                var box = canvas.parentElement;
                box.classList.add('d-flex', 'align-items-center', 'justify-content-center');
                box.innerHTML = '<p class="text-muted-lt small mb-0"><i class="fa-solid fa-chart-line me-2"></i>'
                    + 'Graphique indisponible hors connexion : les chiffres détaillés sont dans le tableau.</p>';
            });
        };
        document.head.appendChild(script);
    }

    function format(unit, value) {
        return unit === 'money' ? money(value) : integer.format(value);
    }

    function buildChart(canvas) {
        var spec;
        try {
            spec = JSON.parse(canvas.getAttribute('data-chart'));
        } catch (e) {
            return;
        }
        var Chart = window.Chart;
        var ink = '#6b7068';
        var grid = 'rgba(22, 48, 31, 0.07)';
        Chart.defaults.font.family = 'Inter, system-ui, sans-serif';
        Chart.defaults.font.size = 12;
        Chart.defaults.color = ink;

        var series = spec.series[0];
        var isDoughnut = spec.kind === 'doughnut';
        var horizontal = spec.kind === 'hbar';
        var type = isDoughnut ? 'doughnut' : (spec.kind === 'line' ? 'line' : 'bar');

        var dataset = {label: series.name, data: series.values};
        if (isDoughnut) {
            dataset.backgroundColor = series.colors;
            dataset.borderColor = '#ffffff';
            dataset.borderWidth = 2;
            dataset.hoverOffset = 4;
        } else if (type === 'line') {
            dataset.borderColor = series.color;
            dataset.backgroundColor = 'rgba(47, 125, 79, 0.10)';
            dataset.fill = true;
            dataset.borderWidth = 2;
            dataset.cubicInterpolationMode = 'monotone'; // courbe lissée qui ne passe jamais sous zéro
            dataset.pointRadius = 0;
            dataset.pointHoverRadius = 5;
            dataset.pointHoverBackgroundColor = series.color;
            dataset.pointHoverBorderColor = '#ffffff';
            dataset.pointHoverBorderWidth = 2;
        } else {
            dataset.backgroundColor = series.color;
            dataset.hoverBackgroundColor = '#245f3c';
            dataset.borderRadius = 4;
            dataset.borderSkipped = 'start';
            dataset.maxBarThickness = horizontal ? 22 : 34;
        }

        var valueAxis = {
            beginAtZero: true,
            grid: {color: grid, drawTicks: false},
            border: {display: false},
            ticks: {
                padding: 8,
                maxTicksLimit: 6,
                callback: function (value) {
                    return spec.unit === 'money' ? shortMoney(value) : integer.format(value);
                }
            }
        };
        var labelAxis = {
            grid: {display: false},
            border: {color: 'rgba(22, 48, 31, 0.15)'},
            ticks: {autoSkip: true, maxRotation: 0, maxTicksLimit: horizontal ? 20 : 10}
        };

        var options = {
            responsive: true,
            maintainAspectRatio: false,
            animation: window.matchMedia('(prefers-reduced-motion: reduce)').matches ? false : {duration: 400},
            interaction: isDoughnut ? {mode: 'nearest', intersect: true} : {mode: 'index', intersect: false},
            plugins: {
                legend: {display: false},
                tooltip: {
                    backgroundColor: '#16301f',
                    padding: 10,
                    cornerRadius: 8,
                    displayColors: isDoughnut,
                    callbacks: {
                        label: function (context) {
                            var value = context.parsed && typeof context.parsed === 'object'
                                ? (horizontal ? context.parsed.x : context.parsed.y) : context.parsed;
                            var name = isDoughnut ? context.label : series.name;
                            return ' ' + name + ' : ' + format(spec.unit, value);
                        },
                        afterLabel: function (context) {
                            if (spec.extra) {
                                var count = spec.extra.values[context.dataIndex];
                                return ' ' + spec.extra.name + ' : ' + integer.format(count);
                            }
                            return '';
                        }
                    }
                }
            }
        };
        if (!isDoughnut) {
            options.indexAxis = horizontal ? 'y' : 'x';
            options.scales = horizontal ? {x: valueAxis, y: labelAxis} : {x: labelAxis, y: valueAxis};
        } else {
            options.cutout = '62%';
        }
        new Chart(canvas, {type: type, data: {labels: spec.labels, datasets: [dataset]}, options: options});
    }

    if (charts.length) {
        loadChartJs(function () {
            charts.forEach(buildChart);
        });
    }

    // ------------------------------------------------- Délais (il y a 12 min)

    function updateAges() {
        var now = Date.now();
        document.querySelectorAll('[data-since]').forEach(function (element) {
            var since = Date.parse(element.getAttribute('data-since'));
            if (isNaN(since)) {
                return;
            }
            var minutes = Math.max(0, Math.floor((now - since) / 60000));
            var late = Number(element.getAttribute('data-late-after') || 0);
            var text;
            if (minutes < 1) {
                text = "à l'instant";
            } else if (minutes < 60) {
                text = 'il y a ' + minutes + ' min';
            } else if (minutes < 24 * 60) {
                var rest = minutes % 60;
                text = 'il y a ' + Math.floor(minutes / 60) + ' h' + (rest ? ' ' + (rest < 10 ? '0' : '') + rest : '');
            } else {
                var days = Math.floor(minutes / 1440);
                text = 'il y a ' + days + (days > 1 ? ' jours' : ' jour');
            }
            element.textContent = text;
            element.classList.toggle('is-late', late > 0 && minutes >= late);
        });
    }

    updateAges();
    setInterval(updateAges, 30000);

    // --------------------------------- File des commandes : rafraîchissement

    var queue = document.querySelector('[data-orders-poll]');
    if (queue) {
        var known = queue.getAttribute('data-signature');
        var url = queue.getAttribute('data-orders-poll');
        var notice = null;

        var busy = function () {
            var active = document.activeElement;
            return (active && /^(INPUT|SELECT|TEXTAREA)$/.test(active.tagName))
                || document.querySelector('.modal.show, .dropdown-menu.show, .offcanvas.show');
        };

        var showNotice = function () {
            if (notice) {
                return;
            }
            notice = document.createElement('div');
            notice.className = 'adm-notice';
            notice.setAttribute('role', 'status');
            notice.innerHTML = '<i class="fa-solid fa-bell"></i><span>Les commandes ont changé.</span>'
                + '<button type="button">Actualiser</button>';
            notice.querySelector('button').addEventListener('click', function () {
                window.location.reload();
            });
            document.body.appendChild(notice);
        };

        setInterval(function () {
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
                .then(function (state) {
                    if (state.signature === known) {
                        return;
                    }
                    if (busy()) {
                        showNotice();
                    } else {
                        window.location.reload();
                    }
                })
                .catch(function () {
                    // réseau coupé ou session expirée : on réessaiera au prochain tour
                });
        }, 15000);
    }

    // ---------------------------------------------- Saisie d'une commande

    var orderForm = document.querySelector('form[data-admin-order]');
    if (orderForm) {
        var applyOrderType = function () {
            var checked = orderForm.querySelector('[name="type"]:checked');
            var type = checked ? checked.value : null;
            orderForm.querySelectorAll('[data-type-section]').forEach(function (section) {
                var types = section.getAttribute('data-type-section').split(' ');
                section.classList.toggle('d-none', types.indexOf(type) < 0);
            });
            updateOrderTotal();
        };
        var applyCustomer = function () {
            var select = orderForm.querySelector('[name="customerId"]');
            var section = orderForm.querySelector('[data-new-customer]');
            if (select && section) {
                section.classList.toggle('d-none', select.value !== '');
            }
        };
        var updateOrderTotal = function () {
            var total = 0;
            orderForm.querySelectorAll('[data-line]').forEach(function (row) {
                var select = row.querySelector('select');
                var quantity = Number((row.querySelector('input') || {}).value || 0);
                var option = select && select.options[select.selectedIndex];
                var price = option ? Number(option.getAttribute('data-price') || 0) : 0;
                var lineTotal = price * quantity;
                total += lineTotal;
                var cell = row.querySelector('[data-line-total]');
                if (cell) {
                    cell.textContent = lineTotal > 0 ? money(lineTotal) : '';
                }
            });
            var checked = orderForm.querySelector('[name="type"]:checked');
            var fee = checked && checked.value === 'LIVRAISON' ? Number(orderForm.getAttribute('data-delivery-fee') || 0) : 0;
            var feeRow = orderForm.querySelector('[data-fee-row]');
            if (feeRow) {
                feeRow.classList.toggle('d-none', fee === 0);
            }
            var output = orderForm.querySelector('[data-order-total]');
            if (output) {
                output.textContent = money(total + fee);
            }
        };
        orderForm.querySelectorAll('[name="type"]').forEach(function (radio) {
            radio.addEventListener('change', applyOrderType);
        });
        var customerSelect = orderForm.querySelector('[name="customerId"]');
        if (customerSelect) {
            customerSelect.addEventListener('change', applyCustomer);
        }
        orderForm.addEventListener('input', updateOrderTotal);
        orderForm.addEventListener('change', updateOrderTotal);
        applyOrderType();
        applyCustomer();
    }

    // -------------------------------------------- Compte : rattachements

    var userForm = document.querySelector('form[data-user-form]');
    if (userForm) {
        var applyRoles = function () {
            userForm.querySelectorAll('[data-role-link]').forEach(function (block) {
                var role = block.getAttribute('data-role-link');
                var box = userForm.querySelector('input[name="roles"][value="' + role + '"]');
                block.classList.toggle('d-none', !(box && box.checked));
            });
        };
        userForm.querySelectorAll('input[name="roles"]').forEach(function (box) {
            box.addEventListener('change', applyRoles);
        });
        applyRoles();
    }

    // ---------------------------------------------------- Photo d'un plat

    document.querySelectorAll('input[type="file"][data-max-size]').forEach(function (input) {
        var max = Number(input.getAttribute('data-max-size'));
        var preview = document.querySelector(input.getAttribute('data-preview') || '#none');
        input.addEventListener('change', function () {
            var file = input.files && input.files[0];
            input.setCustomValidity('');
            if (!file) {
                return;
            }
            if (!/^image\/(jpeg|png|webp)$/.test(file.type)) {
                input.setCustomValidity('Format non supporté : JPEG, PNG ou WebP.');
            } else if (file.size > max) {
                input.setCustomValidity('Image trop lourde : ' + Math.round(max / 1048576) + ' Mo maximum.');
            }
            if (!input.checkValidity()) {
                input.reportValidity();
                input.value = '';
                return;
            }
            if (preview) {
                preview.src = URL.createObjectURL(file);
                preview.classList.remove('d-none');
            }
        });
    });
})();
