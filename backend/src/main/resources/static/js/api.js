(function (global) {
    'use strict';

    const STORAGE_USER_KEY = 'zug_current_user';
    const STORAGE_TOURNAMENT_KEY = 'zug_selected_tournament_id';

    class ApiError extends Error {
        constructor(status, message, fieldErrors) {
            super(message || 'Bilinmeyen sunucu hatası.');
            this.name = 'ApiError';
            this.status = status;
            this.fieldErrors = fieldErrors || null;
        }
    }

    async function apiRequest(path, options) {
        const opts = Object.assign({ method: 'GET' }, options || {});
        const headers = Object.assign({ 'Accept': 'application/json' }, opts.headers || {});

        if (opts.body !== undefined && typeof opts.body !== 'string') {
            headers['Content-Type'] = 'application/json';
            opts.body = JSON.stringify(opts.body);
        } else if (opts.body !== undefined && !headers['Content-Type']) {
            headers['Content-Type'] = 'application/json';
        }
        opts.headers = headers;

        let response;
        try {
            response = await fetch(path, opts);
        } catch (networkErr) {
            throw new ApiError(0, 'Sunucuya bağlanılamadı. Backend servisinin çalıştığından emin olun.');
        }

        const contentType = response.headers.get('content-type') || '';
        let data = null;
        if (contentType.includes('application/json')) {
            try {
                data = await response.json();
            } catch (_) {
                data = null;
            }
        }

        if (!response.ok) {
            let msg = (data && data.message) ? data.message : ('İstek başarısız oldu (HTTP ' + response.status + ').');
            if (data && data.fieldErrors && Object.keys(data.fieldErrors).length > 0) {
                const details = Object.entries(data.fieldErrors)
                    .map(function (entry) { return entry[0] + ': ' + entry[1]; })
                    .join(' | ');
                msg = msg + ' (' + details + ')';
            }
            throw new ApiError(response.status, msg, data ? data.fieldErrors : null);
        }

        return data;
    }

    const api = {
        auth: {
            login: function (kullaniciAdi, sifre) {
                return apiRequest('/api/auth/login', {
                    method: 'POST',
                    body: { kullaniciAdi: kullaniciAdi, sifre: sifre }
                });
            }
        },
        tournaments: {
            list: function () {
                return apiRequest('/api/tournaments');
            },
            get: function (id) {
                return apiRequest('/api/tournaments/' + encodeURIComponent(id));
            },
            create: function (payload) {
                return apiRequest('/api/tournaments', { method: 'POST', body: payload });
            },
            updateStatus: function (id, durum) {
                return apiRequest('/api/tournaments/' + encodeURIComponent(id) + '/status', {
                    method: 'PATCH',
                    body: { durum: durum }
                });
            },
            listPlayers: function (id) {
                return apiRequest('/api/tournaments/' + encodeURIComponent(id) + '/players');
            },
            addPlayer: function (id, payload) {
                return apiRequest('/api/tournaments/' + encodeURIComponent(id) + '/players', {
                    method: 'POST',
                    body: payload
                });
            },
            updatePlayerStatus: function (id, kullaniciId, aktif) {
                return apiRequest('/api/tournaments/' + encodeURIComponent(id) + '/players/' + encodeURIComponent(kullaniciId), {
                    method: 'PATCH',
                    body: { aktif: aktif }
                });
            },
            listRounds: function (id) {
                return apiRequest('/api/tournaments/' + encodeURIComponent(id) + '/rounds');
            },
            startNextRound: function (id) {
                return apiRequest('/api/tournaments/' + encodeURIComponent(id) + '/rounds/next', {
                    method: 'POST'
                });
            },
            getRoundMatches: function (id, turNo) {
                return apiRequest('/api/tournaments/' + encodeURIComponent(id) + '/rounds/' + encodeURIComponent(turNo) + '/matches');
            },
            getPendingMatches: function (id) {
                return apiRequest('/api/tournaments/' + encodeURIComponent(id) + '/matches/pending');
            },
            getStandings: function (id) {
                return apiRequest('/api/tournaments/' + encodeURIComponent(id) + '/standings');
            },
            generateBracket: function (id) {
                return apiRequest('/api/tournaments/' + encodeURIComponent(id) + '/bracket/generate', {
                    method: 'POST'
                });
            },
            getBracket: function (id) {
                return apiRequest('/api/tournaments/' + encodeURIComponent(id) + '/bracket');
            }
        },
        matches: {
            updateResult: function (macId, payload) {
                return apiRequest('/api/matches/' + encodeURIComponent(macId) + '/result', {
                    method: 'PATCH',
                    body: payload
                });
            }
        },
        players: {
            list: function (rol) {
                const query = rol ? ('?rol=' + encodeURIComponent(rol)) : '';
                return apiRequest('/api/players' + query);
            },
            create: function (payload) {
                return apiRequest('/api/players', { method: 'POST', body: payload });
            }
        },
        zones: {
            list: function () {
                return apiRequest('/api/zones');
            },
            create: function (payload) {
                return apiRequest('/api/zones', { method: 'POST', body: payload });
            },
            addBoard: function (bolgeId, payload) {
                return apiRequest('/api/zones/' + encodeURIComponent(bolgeId) + '/boards', {
                    method: 'POST',
                    body: payload || {}
                });
            }
        }
    };

    // Session & Selection Helpers
    function getCurrentUser() {
        try {
            const raw = localStorage.getItem(STORAGE_USER_KEY);
            return raw ? JSON.parse(raw) : null;
        } catch (_) {
            return null;
        }
    }

    function setCurrentUser(user) {
        if (user) {
            localStorage.setItem(STORAGE_USER_KEY, JSON.stringify(user));
        } else {
            localStorage.removeItem(STORAGE_USER_KEY);
        }
    }

    function clearCurrentUser() {
        localStorage.removeItem(STORAGE_USER_KEY);
    }

    function getSelectedTournamentId() {
        const params = new URLSearchParams(window.location.search);
        const fromUrl = params.get('turnuvaId');
        if (fromUrl && !isNaN(Number(fromUrl))) {
            setSelectedTournamentId(Number(fromUrl));
            return Number(fromUrl);
        }
        const raw = localStorage.getItem(STORAGE_TOURNAMENT_KEY);
        return raw && !isNaN(Number(raw)) ? Number(raw) : null;
    }

    function setSelectedTournamentId(id) {
        if (id !== null && id !== undefined) {
            localStorage.setItem(STORAGE_TOURNAMENT_KEY, String(id));
        } else {
            localStorage.removeItem(STORAGE_TOURNAMENT_KEY);
        }
    }

    const DEMO_ACCOUNTS = {
        ADMIN: { kullaniciAdi: 'admin', sifre: '1234', label: 'Yönetici (admin)' },
        HAKEM: { kullaniciAdi: 'hakem', sifre: '1234', label: 'Baş Hakem (hakem)' },
        OYUNCU: { kullaniciAdi: 'kerem_k', sifre: '1234', label: 'Oyuncu (kerem_k)' }
    };

    async function demoLogin(roleKey) {
        const account = DEMO_ACCOUNTS[roleKey];
        if (!account) {
            throw new ApiError(400, 'Geçersiz demo rol seçimi.');
        }
        const user = await api.auth.login(account.kullaniciAdi, account.sifre);
        setCurrentUser(user);
        return user;
    }

    // Formatting Helpers
    function escapeHtml(value) {
        if (value === null || value === undefined) return '';
        return String(value)
            .replace(/&/g, '&amp;')
            .replace(/</g, '&lt;')
            .replace(/>/g, '&gt;')
            .replace(/"/g, '&quot;')
            .replace(/'/g, '&#39;');
    }

    function formatTournamentType(tip) {
        switch (tip) {
            case 'ISVICRE': return 'İsviçre';
            case 'ELEME': return 'Eleme';
            case 'DONER': return 'Döner';
            default: return tip || '-';
        }
    }

    function formatTournamentStatus(durum) {
        switch (durum) {
            case 'DEVAM': return { text: 'OYNANIYOR', label: 'Oynanıyor', cls: 'text-olive-live' };
            case 'HAZIRLIK': return { text: 'HAZIRLIK', label: 'Hazırlık', cls: 'text-amber-pending' };
            case 'BITTI': return { text: 'TAMAMLANDI', label: 'Tamamlandı', cls: 'text-text-secondary' };
            default: return { text: durum || '-', label: durum || '-', cls: 'text-text-secondary' };
        }
    }

    function formatRole(rol) {
        if (rol === 'BAS_HAKEM') return 'Baş Hakem / Yönetici';
        if (rol === 'OYUNCU') return 'Oyuncu';
        return rol || '-';
    }

    function formatBoardCode(bolgeAdi, masaNo) {
        if (!masaNo) return '—';
        if (!bolgeAdi) return 'M-' + masaNo;
        const firstToken = bolgeAdi.trim().split(/\s+/)[0];
        return firstToken + '-' + masaNo;
    }

    function formatScore(sonuc) {
        if (sonuc === '1-0') return '1 – 0';
        if (sonuc === '0-1') return '0 – 1';
        if (sonuc === '1/2-1/2') return '½ – ½';
        return '—';
    }

    function formatTournamentDropdownText(t) {
        const turText = t.mevcutTurNo > 0
            ? ('Tur ' + t.mevcutTurNo + '/' + t.toplamTurSayisi)
            : (t.toplamTurSayisi + ' Tur');
        return t.turnuvaAdi + ' · ' + formatTournamentType(t.turnuvaTipi) + ' · ' + turText;
    }

    // Toast Notifications
    function ensureToastContainer() {
        let container = document.getElementById('zug-toast-container');
        if (!container) {
            container = document.createElement('div');
            container.id = 'zug-toast-container';
            container.className = 'fixed bottom-6 right-6 z-50 flex flex-col gap-2 max-w-md w-full pointer-events-none px-4 sm:px-0';
            document.body.appendChild(container);
        }
        return container;
    }

    function showToast(message, type) {
        const container = ensureToastContainer();
        const variant = type || 'info';
        const borderClass = variant === 'error'
            ? 'border-red-500/70'
            : (variant === 'success' ? 'border-olive-live' : 'border-gold-accent');
        const iconName = variant === 'error'
            ? 'error'
            : (variant === 'success' ? 'check_circle' : 'info');
        const iconColor = variant === 'error'
            ? 'text-red-400'
            : (variant === 'success' ? 'text-olive-live' : 'text-gold-accent');

        const toast = document.createElement('div');
        toast.className = 'pointer-events-auto bg-elevated-surface border ' + borderClass + ' rounded px-4 py-3 shadow-lg flex items-start justify-between gap-3 text-text-primary';
        toast.innerHTML =
            '<div class="flex items-start gap-2.5">' +
            '  <span class="material-symbols-outlined text-lg ' + iconColor + ' shrink-0 mt-0.5">' + iconName + '</span>' +
            '  <span class="font-body text-body-sm leading-snug">' + escapeHtml(message) + '</span>' +
            '</div>' +
            '<button type="button" aria-label="Kapat" class="text-text-secondary hover:text-text-primary text-sm leading-none shrink-0">&times;</button>';

        const closeBtn = toast.querySelector('button');
        const remove = function () {
            if (toast.parentNode) toast.parentNode.removeChild(toast);
        };
        closeBtn.addEventListener('click', remove);
        container.appendChild(toast);
        setTimeout(remove, variant === 'error' ? 6000 : 4000);
    }

    function showApiError(err, fallbackPrefix) {
        const msg = err && err.message ? err.message : 'İşlem sırasında bir hata oluştu.';
        const full = fallbackPrefix ? (fallbackPrefix + ': ' + msg) : msg;
        showToast(full, 'error');
    }

    // Quick Login / Role Switch Modal (usable from any screen)
    function openLoginModal(onLoggedIn) {
        let overlay = document.getElementById('zug-login-modal');
        if (!overlay) {
            overlay = document.createElement('div');
            overlay.id = 'zug-login-modal';
            overlay.className = 'fixed inset-0 z-50 bg-black/70 flex items-center justify-center p-4';
            overlay.innerHTML =
                '<div class="bg-elevated-surface border border-border-strip rounded w-full max-w-md p-6 flex flex-col gap-5">' +
                '  <div class="flex items-center justify-between border-b border-border-hairline pb-3">' +
                '    <div class="flex items-center gap-2">' +
                '      <img src="assets/zug-icon.svg" alt="ZUG" class="h-6 w-6">' +
                '      <h2 class="font-headline text-headline-md text-text-primary">ZUG Hesap Girişi</h2>' +
                '    </div>' +
                '    <button type="button" id="zug-login-close" class="text-text-secondary hover:text-text-primary text-lg leading-none">&times;</button>' +
                '  </div>' +
                '  <form id="zug-login-form" class="flex flex-col gap-3">' +
                '    <div>' +
                '      <label class="block font-label text-label-sm uppercase tracking-wider text-text-secondary mb-1">Kullanıcı Adı</label>' +
                '      <input id="zug-login-username" type="text" required placeholder="ör. admin, hakem, kerem_k" class="w-full px-3 py-2 rounded border border-border-hairline bg-canvas text-text-primary font-body text-body-sm focus:outline-none focus:border-gold-accent">' +
                '    </div>' +
                '    <div>' +
                '      <label class="block font-label text-label-sm uppercase tracking-wider text-text-secondary mb-1">Şifre</label>' +
                '      <input id="zug-login-password" type="password" required placeholder="Demo şifre: 1234" class="w-full px-3 py-2 rounded border border-border-hairline bg-canvas text-text-primary font-body text-body-sm focus:outline-none focus:border-gold-accent">' +
                '    </div>' +
                '    <button type="submit" class="mt-1 w-full py-2 rounded bg-dark-primary text-dark-on-primary font-title text-title-md hover:opacity-90 transition-opacity">Giriş Yap</button>' +
                '  </form>' +
                '  <div class="border-t border-border-hairline pt-4 flex flex-col gap-2">' +
                '    <span class="font-label text-label-sm uppercase tracking-wider text-text-secondary">Tek Tıkla Demo Girişi (Şifre: 1234)</span>' +
                '    <div class="grid grid-cols-3 gap-2">' +
                '      <button type="button" data-demo="ADMIN" class="zug-demo-btn px-2 py-2 rounded border border-border-strip bg-header-surface hover:bg-row-tint text-text-primary font-label text-label-md transition-colors">Yönetici</button>' +
                '      <button type="button" data-demo="HAKEM" class="zug-demo-btn px-2 py-2 rounded border border-border-strip bg-header-surface hover:bg-row-tint text-text-primary font-label text-label-md transition-colors">Baş Hakem</button>' +
                '      <button type="button" data-demo="OYUNCU" class="zug-demo-btn px-2 py-2 rounded border border-border-strip bg-header-surface hover:bg-row-tint text-text-primary font-label text-label-md transition-colors">Oyuncu</button>' +
                '    </div>' +
                '  </div>' +
                '</div>';
            document.body.appendChild(overlay);
        }

        overlay.classList.remove('hidden');

        const close = function () {
            overlay.classList.add('hidden');
        };
        overlay.querySelector('#zug-login-close').onclick = close;
        overlay.onclick = function (e) {
            if (e.target === overlay) close();
        };

        const form = overlay.querySelector('#zug-login-form');
        form.onsubmit = async function (e) {
            e.preventDefault();
            const username = overlay.querySelector('#zug-login-username').value.trim();
            const password = overlay.querySelector('#zug-login-password').value;
            try {
                const user = await api.auth.login(username, password);
                setCurrentUser(user);
                close();
                showToast('Hoş geldiniz, ' + user.adSoyad, 'success');
                if (typeof onLoggedIn === 'function') onLoggedIn(user);
            } catch (err) {
                showApiError(err);
            }
        };

        overlay.querySelectorAll('.zug-demo-btn').forEach(function (btn) {
            btn.onclick = async function () {
                const roleKey = btn.getAttribute('data-demo');
                try {
                    const user = await demoLogin(roleKey);
                    close();
                    showToast('Demo girişi yapıldı: ' + user.adSoyad, 'success');
                    if (typeof onLoggedIn === 'function') onLoggedIn(user);
                } catch (err) {
                    showApiError(err);
                }
            };
        });
    }

    function bindHeaderAuth(userLabelId, authActionId, onAuthChange) {
        const userEl = document.getElementById(userLabelId);
        const actionEl = document.getElementById(authActionId);
        const user = getCurrentUser();

        if (userEl) {
            if (user) {
                const badge = user.rol === 'BAS_HAKEM' ? 'Baş Hakem' : (user.eloPuani || 1200);
                userEl.textContent = user.adSoyad + ' · ' + badge;
                userEl.onclick = function () { openLoginModal(onAuthChange); };
                userEl.title = 'Rol değiştirmek için tıklayın';
                userEl.classList.add('cursor-pointer', 'hover:text-gold-accent', 'transition-colors');
            } else {
                userEl.textContent = 'Misafir';
                userEl.onclick = function () { openLoginModal(onAuthChange); };
                userEl.classList.add('cursor-pointer', 'hover:text-gold-accent', 'transition-colors');
            }
        }

        if (actionEl) {
            if (user) {
                actionEl.textContent = 'Çıkış';
                actionEl.onclick = function (e) {
                    e.preventDefault();
                    clearCurrentUser();
                    showToast('Oturum kapatıldı.', 'info');
                    if (typeof onAuthChange === 'function') onAuthChange(null);
                };
            } else {
                actionEl.textContent = 'Giriş';
                actionEl.onclick = function (e) {
                    e.preventDefault();
                    openLoginModal(onAuthChange);
                };
            }
        }
    }

    function setupTournamentDropdown(tournaments, selectedId, onSelect) {
        const btn = document.getElementById('tournament-dropdown-btn');
        const menu = document.getElementById('tournament-dropdown-menu');
        const label = document.getElementById('selected-tournament-label');
        const statusBadge = document.getElementById('selected-tournament-status');

        if (!btn || !menu || !label) return null;

        let activeTournament = null;
        if (tournaments && tournaments.length > 0) {
            activeTournament = tournaments.find(function (t) { return t.turnuvaId === selectedId; })
                || tournaments.find(function (t) { return t.durum === 'DEVAM'; })
                || tournaments[0];
            setSelectedTournamentId(activeTournament.turnuvaId);
        }

        if (activeTournament) {
            const st = formatTournamentStatus(activeTournament.durum);
            label.textContent = formatTournamentDropdownText(activeTournament);
            if (statusBadge) {
                statusBadge.textContent = st.text;
                statusBadge.className = 'font-label text-label-sm uppercase tracking-wider shrink-0 ' + st.cls;
            }
        } else {
            label.textContent = 'Turnuva bulunamadı';
            if (statusBadge) {
                statusBadge.textContent = '';
            }
        }

        menu.innerHTML = '';
        if (!tournaments || tournaments.length === 0) {
            menu.innerHTML = '<div class="px-lg py-sm font-body text-body-sm text-text-secondary">Henüz turnuva oluşturulmamış.</div>';
        } else {
            tournaments.forEach(function (t) {
                const isSelected = activeTournament && t.turnuvaId === activeTournament.turnuvaId;
                const st = formatTournamentStatus(t.durum);
                const opt = document.createElement('button');
                opt.type = 'button';
                opt.setAttribute('role', 'option');
                opt.setAttribute('aria-selected', isSelected ? 'true' : 'false');
                opt.className = 'w-full text-left px-lg py-sm flex items-center justify-between gap-xl hover:bg-row-tint transition-colors duration-state-change ease-state-change';
                opt.innerHTML =
                    '<span class="font-body text-body-md ' + (isSelected ? 'text-text-primary' : 'text-text-secondary') + '">' +
                    escapeHtml(formatTournamentDropdownText(t)) +
                    '</span>' +
                    '<span class="font-label text-label-sm uppercase ' + st.cls + '">' + escapeHtml(st.text) + '</span>';

                opt.addEventListener('click', function () {
                    setSelectedTournamentId(t.turnuvaId);
                    menu.setAttribute('hidden', '');
                    btn.setAttribute('aria-expanded', 'false');
                    if (typeof onSelect === 'function') onSelect(t);
                });
                menu.appendChild(opt);
            });
        }

        if (!btn.dataset.bound) {
            btn.dataset.bound = 'true';
            btn.addEventListener('click', function (e) {
                e.stopPropagation();
                const isOpen = !menu.hasAttribute('hidden');
                if (isOpen) {
                    menu.setAttribute('hidden', '');
                    btn.setAttribute('aria-expanded', 'false');
                } else {
                    menu.removeAttribute('hidden');
                    btn.setAttribute('aria-expanded', 'true');
                }
            });
            document.addEventListener('click', function () {
                menu.setAttribute('hidden', '');
                btn.setAttribute('aria-expanded', 'false');
            });
        }

        return activeTournament;
    }

    function renderPlayerStrip(containerId, user, tournament, currentRoundNo, matches, onLoginCallback) {
        const container = document.getElementById(containerId);
        if (!container) return;

        if (!user) {
            container.innerHTML =
                '<div class="flex flex-wrap items-center justify-between gap-md w-full">' +
                '  <div class="flex flex-wrap items-center gap-md">' +
                '    <span class="font-label text-label-sm uppercase tracking-wider text-text-secondary">OTURUM AÇILMADI</span>' +
                '    <span class="font-body text-body-sm text-text-primary">Sıradaki maçınızı görmek veya hakem/yönetim işlemlerini yapmak için giriş yapın.</span>' +
                '  </div>' +
                '  <div class="flex items-center gap-sm">' +
                '    <button type="button" id="strip-demo-player" class="px-md py-xs rounded border border-border-strip bg-header-surface hover:bg-row-tint font-label text-label-md text-text-primary transition-colors">Oyuncu Demo</button>' +
                '    <button type="button" id="strip-demo-referee" class="px-md py-xs rounded border border-border-strip bg-header-surface hover:bg-row-tint font-label text-label-md text-text-primary transition-colors">Hakem Demo</button>' +
                '    <button type="button" id="strip-open-login" class="px-md py-xs rounded bg-dark-primary text-dark-on-primary font-title text-title-md hover:opacity-90">Giriş Yap</button>' +
                '  </div>' +
                '</div>';

            container.querySelector('#strip-open-login').onclick = function () { openLoginModal(onLoginCallback); };
            container.querySelector('#strip-demo-player').onclick = async function () {
                try {
                    const u = await demoLogin('OYUNCU');
                    showToast('Demo girişi: ' + u.adSoyad, 'success');
                    if (onLoginCallback) onLoginCallback(u);
                } catch (err) { showApiError(err); }
            };
            container.querySelector('#strip-demo-referee').onclick = async function () {
                try {
                    const u = await demoLogin('HAKEM');
                    showToast('Demo girişi: ' + u.adSoyad, 'success');
                    if (onLoginCallback) onLoginCallback(u);
                } catch (err) { showApiError(err); }
            };
            return;
        }

        // Logged-in user: check if they have a match in current round
        const myMatch = (matches || []).find(function (m) {
            return m.beyazOyuncuId === user.kullaniciId || m.siyahOyuncuId === user.kullaniciId;
        });

        if (myMatch) {
            const boardText = myMatch.bay
                ? 'BAY (Otomatik +1 Puan)'
                : (myMatch.bolgeAdi && myMatch.masaNo ? (myMatch.bolgeAdi + ', Masa ' + myMatch.masaNo) : 'Masa Atanmadı');
            const isWhite = myMatch.beyazOyuncuId === user.kullaniciId;
            const whiteLabel = isWhite ? 'Sen' : (myMatch.beyazOyuncuAdSoyad || 'Belirlenmedi');
            const blackLabel = myMatch.bay ? 'BAY' : (!isWhite ? 'Sen' : (myMatch.siyahOyuncuAdSoyad || 'Belirlenmedi'));
            const statusText = myMatch.onayDurumu === 'ONAYLANDI'
                ? ('ONAYLANDI · ' + formatScore(myMatch.sonuc))
                : (myMatch.onayDurumu === 'ITIRAZ' ? 'İTİRAZDA' : 'OYNANIYOR');
            const statusCls = myMatch.onayDurumu === 'ONAYLANDI'
                ? 'text-text-secondary'
                : (myMatch.onayDurumu === 'ITIRAZ' ? 'text-amber-pending' : 'text-olive-live');

            container.innerHTML =
                '<div class="flex flex-wrap items-center gap-md">' +
                '  <span class="font-label text-label-sm uppercase tracking-wider text-text-secondary">SIRADAKİ MAÇIN · TUR ' + escapeHtml(currentRoundNo || myMatch.turNo || '-') + '</span>' +
                '  <span class="font-title text-title-md text-text-primary">' + escapeHtml(boardText) + '</span>' +
                '</div>' +
                '<div class="flex items-center gap-md">' +
                '  <div class="inline-flex items-center gap-sm">' +
                '    <span class="inline-block w-2.5 h-2.5 rounded-sm bg-text-primary shrink-0" aria-label="Beyaz taş"></span>' +
                '    <span class="font-title text-title-md text-text-primary tabular-nums">' + escapeHtml(whiteLabel) + '</span>' +
                (myMatch.beyazOyuncuElo ? '    <span class="font-mono text-mono-sm text-text-secondary tabular-nums">(' + escapeHtml(myMatch.beyazOyuncuElo) + ')</span>' : '') +
                '  </div>' +
                '  <span class="font-body text-body-sm text-text-secondary">vs</span>' +
                '  <div class="inline-flex items-center gap-sm">' +
                '    <span class="inline-block w-2.5 h-2.5 rounded-sm bg-canvas border border-text-secondary shrink-0" aria-label="Siyah taş"></span>' +
                '    <span class="font-title text-title-md text-text-primary tabular-nums">' + escapeHtml(blackLabel) + '</span>' +
                (myMatch.siyahOyuncuElo ? '    <span class="font-mono text-mono-sm text-text-secondary tabular-nums">(' + escapeHtml(myMatch.siyahOyuncuElo) + ')</span>' : '') +
                '  </div>' +
                '</div>' +
                '<span class="font-label text-label-sm uppercase tracking-wider shrink-0 ' + statusCls + '">' + escapeHtml(statusText) + '</span>';
            return;
        }

        const roleLabel = user.rol === 'BAS_HAKEM' ? 'BAŞ HAKEM / YÖNETİCİ' : 'OYUNCU';
        const infoText = user.rol === 'BAS_HAKEM'
            ? 'Aktif turnuvayı izliyorsunuz. Skor onaylamak için Hakem Paneli\'ne veya tur başlatmak için Yönetim Paneli\'ne geçebilirsiniz.'
            : (tournament ? ('Seçili turnuvada (Tur ' + (currentRoundNo || 0) + ') şu an atanmış bir maçınız bulunmuyor.') : 'Henüz seçili turnuva yok.');

        container.innerHTML =
            '<div class="flex flex-wrap items-center justify-between gap-md w-full">' +
            '  <div class="flex flex-wrap items-center gap-md">' +
            '    <span class="font-label text-label-sm uppercase tracking-wider text-gold-accent">' + escapeHtml(roleLabel) + '</span>' +
            '    <span class="font-body text-body-sm text-text-primary">' + escapeHtml(infoText) + '</span>' +
            '  </div>' +
            '  <span class="font-mono text-mono-sm text-text-secondary tabular-nums">' + escapeHtml(user.adSoyad) + '</span>' +
            '</div>';
    }

    global.ZugApi = {
        ApiError: ApiError,
        api: api,
        getCurrentUser: getCurrentUser,
        setCurrentUser: setCurrentUser,
        clearCurrentUser: clearCurrentUser,
        getSelectedTournamentId: getSelectedTournamentId,
        setSelectedTournamentId: setSelectedTournamentId,
        demoLogin: demoLogin,
        escapeHtml: escapeHtml,
        formatTournamentType: formatTournamentType,
        formatTournamentStatus: formatTournamentStatus,
        formatRole: formatRole,
        formatBoardCode: formatBoardCode,
        formatScore: formatScore,
        formatTournamentDropdownText: formatTournamentDropdownText,
        showToast: showToast,
        showApiError: showApiError,
        openLoginModal: openLoginModal,
        bindHeaderAuth: bindHeaderAuth,
        setupTournamentDropdown: setupTournamentDropdown,
        renderPlayerStrip: renderPlayerStrip
    };
})(window);
