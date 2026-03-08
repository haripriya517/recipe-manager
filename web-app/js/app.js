/* ═══════════════════════════════════════════════════════════
   Recipe Manager – jQuery SPA
   ═══════════════════════════════════════════════════════════ */
$(function () {

    // ── Constants ─────────────────────────────────────────────
    var API   = '/api/v1';
    var TOKEN_KEY = 'rm_token';
    var USER_KEY  = 'rm_user';

    // ── State ─────────────────────────────────────────────────
    var currentPage  = 0;
    var pageSize     = 12;
    var totalPages   = 1;
    var currentRecipe = null;   // recipe being viewed in detail

    // ═══════════════════════════════════════════════════════════
    //  UTILITIES
    // ═══════════════════════════════════════════════════════════

    function getToken()    { return localStorage.getItem(TOKEN_KEY); }
    function getUsername()  { return localStorage.getItem(USER_KEY); }
    function setAuth(token, username) {
        localStorage.setItem(TOKEN_KEY, token);
        localStorage.setItem(USER_KEY, username);
    }
    function clearAuth() {
        localStorage.removeItem(TOKEN_KEY);
        localStorage.removeItem(USER_KEY);
    }

    function toast(msg, type) {
        type = type || 'info';
        var $t = $('<div class="toast toast-' + type + '">' + escapeHtml(msg) + '</div>');
        $('#toast-container').append($t);
        setTimeout(function () { $t.fadeOut(300, function () { $t.remove(); }); }, 3500);
    }

    function escapeHtml(str) {
        if (!str) return '';
        return str.replace(/&/g,'&amp;').replace(/</g,'&lt;').replace(/>/g,'&gt;')
                  .replace(/"/g,'&quot;');
    }

    function formatDate(iso) {
        if (!iso) return '';
        var d = new Date(iso);
        return d.toLocaleDateString('en-GB', { day: 'numeric', month: 'short', year: 'numeric' });
    }

    // ── AJAX defaults (attach JWT) ────────────────────────────
    $.ajaxSetup({
        beforeSend: function (xhr, settings) {
            var token = getToken();
            // Don't attach token to auth endpoints or CDN
            if (token && settings.url && settings.url.indexOf('/api/') === 0) {
                xhr.setRequestHeader('Authorization', 'Bearer ' + token);
            }
        }
    });

    // Global AJAX error handler for 401 (token expired)
    $(document).ajaxError(function (_e, xhr) {
        if (xhr.status === 401 && getToken()) {
            clearAuth();
            showAuthView();
            toast('Session expired – please sign in again', 'error');
        }
    });

    // ═══════════════════════════════════════════════════════════
    //  VIEW SWITCHING
    // ═══════════════════════════════════════════════════════════

    function showAuthView() {
        $('#app-view').hide();
        $('#auth-view').show();
    }
    function showAppView() {
        $('#auth-view').hide();
        $('#app-view').show();
        $('#navbar-username').text(getUsername());
        loadRecipes();
    }

    // Boot: check existing token
    if (getToken()) {
        showAppView();
    } else {
        showAuthView();
    }

    // ═══════════════════════════════════════════════════════════
    //  AUTH
    // ═══════════════════════════════════════════════════════════

    // Toggle forms
    $('#show-register').on('click', function (e) {
        e.preventDefault();
        $('#login-form').hide();
        $('#register-form').show();
    });
    $('#show-login').on('click', function (e) {
        e.preventDefault();
        $('#register-form').hide();
        $('#login-form').show();
    });

    // Login
    $('#login-form').on('submit', function (e) {
        e.preventDefault();
        var data = {
            username: $('#login-username').val().trim(),
            password: $('#login-password').val()
        };
        $.ajax({
            url: API + '/auth/login',
            method: 'POST',
            contentType: 'application/json',
            data: JSON.stringify(data)
        }).done(function (res) {
            setAuth(res.token, res.username);
            toast('Welcome back, ' + res.username + '!', 'success');
            showAppView();
        }).fail(function (xhr) {
            var msg = (xhr.responseJSON && xhr.responseJSON.message) || 'Invalid credentials';
            toast(msg, 'error');
        });
    });

    // Register
    $('#register-form').on('submit', function (e) {
        e.preventDefault();
        var pw  = $('#reg-password').val();
        var pw2 = $('#reg-password-confirm').val();
        if (pw !== pw2) { toast('Passwords do not match', 'error'); return; }

        var data = { username: $('#reg-username').val().trim(), password: pw };
        $.ajax({
            url: API + '/auth/register',
            method: 'POST',
            contentType: 'application/json',
            data: JSON.stringify(data)
        }).done(function (res) {
            setAuth(res.token, res.username);
            toast('Account created – welcome!', 'success');
            showAppView();
        }).fail(function (xhr) {
            var msg = (xhr.responseJSON && xhr.responseJSON.message) || 'Registration failed';
            toast(msg, 'error');
        });
    });

    // Logout
    $('#btn-logout').on('click', function () {
        clearAuth();
        showAuthView();
        toast('Signed out', 'info');
    });

    // ═══════════════════════════════════════════════════════════
    //  RECIPE LIST
    // ═══════════════════════════════════════════════════════════

    function buildQueryParams() {
        var sortVal = $('#filter-sort').val() || 'createdAt,desc';
        var params = { page: currentPage, size: pageSize, sort: sortVal };

        var veg = $('#filter-vegetarian').val();
        if (veg === 'true')  params.vegetarian = true;
        if (veg === 'false') params.vegetarian = false;

        var servings = $('#filter-servings').val();
        if (servings) params.servings = parseInt(servings, 10);

        var inc = $('#filter-include').val().trim();
        if (inc) params.includeIngredients = inc.split(',').map(function(s){ return s.trim(); }).filter(Boolean);

        var exc = $('#filter-exclude').val().trim();
        if (exc) params.excludeIngredients = exc.split(',').map(function(s){ return s.trim(); }).filter(Boolean);

        var search = $('#filter-instruction-search').val().trim();
        if (search) params.instructionSearch = search;

        return params;
    }

    // Count active filters and show chips
    function updateFilterUI() {
        var count = 0;
        var chips = [];

        var veg = $('#filter-vegetarian').val();
        if (veg === 'true')  { count++; chips.push({ label: '🌱 Vegetarian', field: 'filter-vegetarian' }); }
        if (veg === 'false') { count++; chips.push({ label: '🍖 Non-veg', field: 'filter-vegetarian' }); }

        var servings = $('#filter-servings').val();
        if (servings) { count++; chips.push({ label: servings + ' servings', field: 'filter-servings' }); }

        var inc = $('#filter-include').val().trim();
        if (inc) { count++; chips.push({ label: '+ ' + inc, field: 'filter-include' }); }

        var exc = $('#filter-exclude').val().trim();
        if (exc) { count++; chips.push({ label: '− ' + exc, field: 'filter-exclude' }); }

        var search = $('#filter-instruction-search').val().trim();
        if (search) { count++; chips.push({ label: '🔍 ' + search, field: 'filter-instruction-search' }); }

        var $badge = $('#filter-count');
        if (count > 0) {
            $badge.text(count).show();
        } else {
            $badge.hide();
        }

        var $chips = $('#filter-chips').empty();
        chips.forEach(function (c) {
            $chips.append(
                '<span class="filter-chip" data-field="' + c.field + '">' +
                escapeHtml(c.label) +
                '<button class="chip-remove" data-field="' + c.field + '">&times;</button>' +
                '</span>'
            );
        });
    }

    function loadRecipes() {
        var params = buildQueryParams();
        $.ajax({
            url: API + '/recipes',
            method: 'GET',
            data: params,
            traditional: true     // serialize arrays as repeated params
        }).done(function (page) {
            renderRecipes(page.content || []);
            totalPages = page.totalPages || 1;
            currentPage = page.number || 0;
            updatePagination(page);
        }).fail(function () {
            toast('Failed to load recipes', 'error');
        });
    }

    function renderRecipes(recipes) {
        var $grid = $('#recipe-grid').empty();
        if (!recipes.length) {
            $grid.hide();
            $('#pagination').hide();
            $('#empty-state').show();
            return;
        }
        $('#empty-state').hide();
        $grid.show();
        $('#pagination').show();

        recipes.forEach(function (r) {
            var imgHtml;
            var imgSrc = r.imageUrl ? '/' + escapeHtml(r.imageUrl) : '/img/default-recipe.svg';
            imgHtml = '<img src="' + imgSrc + '" alt="' + escapeHtml(r.name) + '">';

            var badgeClass = r.vegetarian ? 'badge-veg' : 'badge-non-veg';
            var badgeText  = r.vegetarian ? '🌱 Veg' : '🍖 Non-Veg';

            var ingText = (r.ingredients || []).map(function(i){ return i.name; }).join(', ');

            var card = '' +
                '<div class="recipe-card" data-id="' + r.id + '">' +
                '  <div class="card-image">' + imgHtml + '</div>' +
                '  <div class="card-body">' +
                '    <div class="card-title">' + escapeHtml(r.name) + '</div>' +
                '    <div class="card-meta">' +
                '      <span class="badge ' + badgeClass + '">' + badgeText + '</span>' +
                '      <span>🍽️ ' + r.servings + ' servings</span>' +
                '    </div>' +
                '    <div class="card-ingredients">' + escapeHtml(ingText) + '</div>' +
                '  </div>' +
                '  <div class="card-footer">' +
                '    <span class="card-owner">by ' + escapeHtml(r.ownerUsername) + '</span>' +
                '    <span>' + formatDate(r.createdAt) + '</span>' +
                '  </div>' +
                '</div>';
            $grid.append(card);
        });
    }

    function updatePagination(page) {
        var $prev = $('#btn-prev-page');
        var $next = $('#btn-next-page');
        $prev.prop('disabled', page.first);
        $next.prop('disabled', page.last);
        $('#page-info').text('Page ' + (page.number + 1) + ' of ' + (page.totalPages || 1));
    }

    $('#btn-prev-page').on('click', function () {
        if (currentPage > 0) { currentPage--; loadRecipes(); }
    });
    $('#btn-next-page').on('click', function () {
        if (currentPage < totalPages - 1) { currentPage++; loadRecipes(); }
    });

    // ── Filters ───────────────────────────────────────────────

    // Debounce helper — waits for user to stop typing
    var filterTimer = null;
    function debounceFilter() {
        clearTimeout(filterTimer);
        filterTimer = setTimeout(function () {
            currentPage = 0;
            updateFilterUI();
            loadRecipes();
        }, 400);
    }

    // Auto-apply on ANY filter control change
    $(document).on('change', '.filter-control', function () {
        currentPage = 0;
        updateFilterUI();
        loadRecipes();
    });

    // Debounced auto-apply for text inputs (typing)
    $(document).on('input', 'input.filter-control[type="text"], input.filter-control[type="number"]', function () {
        debounceFilter();
    });

    // Explicit apply button (still useful on mobile)
    $('#btn-apply-filters').on('click', function () {
        currentPage = 0;
        updateFilterUI();
        loadRecipes();
    });

    // Clear all filters
    $('#btn-clear-filters').on('click', function () {
        $('#filter-vegetarian').val('');
        $('#filter-servings').val('');
        $('#filter-include').val('');
        $('#filter-exclude').val('');
        $('#filter-instruction-search').val('');
        $('#filter-sort').val('createdAt,desc');
        $('#search-name').val('');
        currentPage = 0;
        updateFilterUI();
        loadRecipes();
    });

    // Remove individual filter chip
    $(document).on('click', '.chip-remove', function () {
        var field = $(this).data('field');
        var $el = $('#' + field);
        if ($el.is('select')) {
            $el.val('');
        } else {
            $el.val('');
        }
        currentPage = 0;
        updateFilterUI();
        loadRecipes();
    });

    // Quick name search in toolbar (client-side highlight, server-side via instructionSearch is separate)
    var nameTimer = null;
    $('#search-name').on('input', function () {
        clearTimeout(nameTimer);
        var query = $(this).val().trim().toLowerCase();
        nameTimer = setTimeout(function () {
            // Client-side filter over current page cards
            if (!query) {
                $('.recipe-card').show();
                return;
            }
            $('.recipe-card').each(function () {
                var title = $(this).find('.card-title').text().toLowerCase();
                $(this).toggle(title.indexOf(query) !== -1);
            });
        }, 200);
    });

    // ═══════════════════════════════════════════════════════════
    //  RECIPE FORM (Create / Edit)
    // ═══════════════════════════════════════════════════════════

    function openRecipeModal(recipe) {
        $('#recipe-form')[0].reset();
        $('#recipe-id').val('');
        $('#ingredients-list').empty();

        if (recipe) {
            // Edit mode
            $('#modal-title').text('Edit Recipe');
            $('#recipe-id').val(recipe.id);
            $('#recipe-name').val(recipe.name);
            $('#recipe-servings').val(recipe.servings);
            $('#recipe-vegetarian').prop('checked', recipe.vegetarian);
            $('#recipe-instructions').val(recipe.instructions);
            (recipe.ingredients || []).forEach(function (ing) {
                addIngredientRow(ing.name, ing.amount, ing.unit);
            });
        } else {
            // Create mode
            $('#modal-title').text('New Recipe');
            addIngredientRow('', '', '');
        }
        $('#recipe-modal').show();
    }

    function closeRecipeModal() {
        $('#recipe-modal').hide();
    }

    var UNIT_OPTIONS = [
        { value: '',     label: 'Unit *' },
        { value: 'g',    label: 'Grams (g)' },
        { value: 'kg',   label: 'Kilograms (kg)' },
        { value: 'ml',   label: 'Millilitres (ml)' },
        { value: 'l',    label: 'Litres (l)' },
        { value: 'tsp',  label: 'Teaspoon (tsp)' },
        { value: 'tbsp', label: 'Tablespoon (tbsp)' },
        { value: 'cup',  label: 'Cup' },
        { value: 'pcs',  label: 'Pieces (pcs)' },
        { value: 'pinch',label: 'Pinch' },
        { value: 'slice',label: 'Slice' },
        { value: 'clove',label: 'Clove' },
        { value: 'bunch',label: 'Bunch' }
    ];

    function buildUnitSelect(selected) {
        var html = '<select class="ing-unit" required>';
        UNIT_OPTIONS.forEach(function (opt) {
            var sel = (opt.value === (selected || '')) ? ' selected' : '';
            var dis = opt.value === '' ? ' disabled' : '';
            html += '<option value="' + opt.value + '"' + sel + dis + '>' + opt.label + '</option>';
        });
        html += '</select>';
        return html;
    }

    function addIngredientRow(name, amount, unit) {
        var row = '' +
            '<div class="ingredient-row">' +
            '  <input type="text" class="ing-name" placeholder="Ingredient *" value="' + escapeHtml(name || '') + '" required>' +
            '  <input type="number" class="ing-amount" placeholder="Amount *" step="any" min="0.01" value="' + (amount || '') + '" required>' +
            '  ' + buildUnitSelect(unit) +
            '  <button type="button" class="btn-remove-ing" title="Remove">&times;</button>' +
            '</div>';
        $('#ingredients-list').append(row);
    }

    $('#btn-add-ingredient').on('click', function () {
        addIngredientRow('', '', '');
    });

    $(document).on('click', '.btn-remove-ing', function () {
        $(this).closest('.ingredient-row').remove();
        // Keep at least one row
        if ($('#ingredients-list .ingredient-row').length === 0) {
            addIngredientRow('', '', '');
        }
    });

    // Clear validation error on user interaction
    $(document).on('input change', '.field-error', function () {
        $(this).removeClass('field-error');
    });

    $('#btn-new-recipe').on('click', function () { openRecipeModal(null); });
    $('#modal-close, #btn-cancel-recipe').on('click', closeRecipeModal);

    // Close modal on overlay click
    $('#recipe-modal').on('click', function (e) {
        if ($(e.target).hasClass('modal-overlay')) closeRecipeModal();
    });

    // Submit create/edit
    $('#recipe-form').on('submit', function (e) {
        e.preventDefault();

        // ── Validate ingredients ──────────────────────────────
        var ingredients = [];
        var ingValid = true;
        $('#ingredients-list .ingredient-row').each(function () {
            var $row = $(this);
            var $name   = $row.find('.ing-name');
            var $amount = $row.find('.ing-amount');
            var $unit   = $row.find('.ing-unit');

            // reset validation state
            $name.removeClass('field-error');
            $amount.removeClass('field-error');
            $unit.removeClass('field-error');

            var n   = $name.val().trim();
            var amt = $amount.val();
            var u   = $unit.val();

            if (!n && !amt && !u) return; // skip completely empty rows

            if (!n)   { $name.addClass('field-error');   ingValid = false; }
            if (!amt || parseFloat(amt) <= 0) { $amount.addClass('field-error'); ingValid = false; }
            if (!u)   { $unit.addClass('field-error');   ingValid = false; }

            if (n) {
                var ing = { name: n };
                if (amt && parseFloat(amt) > 0) ing.amount = parseFloat(amt);
                if (u) ing.unit = u;
                ingredients.push(ing);
            }
        });

        if (!ingValid) {
            toast('Please fill in all ingredient fields (name, amount & unit)', 'error');
            return;
        }

        if (ingredients.length === 0) {
            toast('Add at least one ingredient', 'error');
            return;
        }

        // ── Validate top-level fields ────────────────────────
        var recipeName = $('#recipe-name').val().trim();
        var servingsVal = $('#recipe-servings').val();
        var instructions = $('#recipe-instructions').val().trim();
        var formValid = true;

        $('.field-error').not('#ingredients-list .field-error').removeClass('field-error');

        if (!recipeName)   { $('#recipe-name').addClass('field-error');   formValid = false; }
        if (!servingsVal || parseInt(servingsVal, 10) < 1) { $('#recipe-servings').addClass('field-error'); formValid = false; }
        if (!instructions) { $('#recipe-instructions').addClass('field-error'); formValid = false; }

        if (!formValid) {
            toast('Please fill in all required fields', 'error');
            return;
        }

        var payload = {
            name:         recipeName,
            vegetarian:   $('#recipe-vegetarian').is(':checked'),
            servings:     parseInt(servingsVal, 10),
            ingredients:  ingredients,
            instructions: instructions
        };

        var recipeId = $('#recipe-id').val();
        var isEdit   = !!recipeId;

        $.ajax({
            url: API + '/recipes' + (isEdit ? '/' + recipeId : ''),
            method: isEdit ? 'PUT' : 'POST',
            contentType: 'application/json',
            data: JSON.stringify(payload)
        }).done(function () {
            toast(isEdit ? 'Recipe updated!' : 'Recipe created!', 'success');
            closeRecipeModal();
            loadRecipes();
        }).fail(function (xhr) {
            var msg = 'Save failed';
            if (xhr.responseJSON) {
                if (xhr.responseJSON.validationErrors) {
                    var errors = xhr.responseJSON.validationErrors;
                    msg = Object.keys(errors).map(function(k){ return errors[k]; }).join('. ');
                } else if (xhr.responseJSON.message) {
                    msg = xhr.responseJSON.message;
                }
            }
            toast(msg, 'error');
        });
    });

    // ═══════════════════════════════════════════════════════════
    //  RECIPE DETAIL
    // ═══════════════════════════════════════════════════════════

    $(document).on('click', '.recipe-card', function () {
        var id = $(this).data('id');
        openDetailModal(id);
    });

    function openDetailModal(id) {
        $.ajax({
            url: API + '/recipes/' + id,
            method: 'GET'
        }).done(function (r) {
            currentRecipe = r;
            renderDetail(r);
            $('#detail-modal').show();
        }).fail(function () {
            toast('Could not load recipe', 'error');
        });
    }

    function renderDetail(r) {
        $('#detail-title').text(r.name);

        var html = '';

        // Image
        var detailSrc = r.imageUrl ? '/' + escapeHtml(r.imageUrl) : '/img/default-recipe.svg';
        html += '<img src="' + detailSrc + '" alt="' + escapeHtml(r.name) + '" class="detail-image">';

        // Badges
        var badgeClass = r.vegetarian ? 'badge-veg' : 'badge-non-veg';
        var badgeText  = r.vegetarian ? '🌱 Vegetarian' : '🍖 Non-Vegetarian';
        html += '<div class="detail-badges">' +
                '  <span class="badge ' + badgeClass + '">' + badgeText + '</span>' +
                '  <span class="badge" style="background:var(--primary-light);color:var(--primary-dark);">🍽️ ' + r.servings + ' servings</span>' +
                '</div>';

        // Ingredients
        html += '<div class="detail-section"><h3>Ingredients</h3><ul>';
        (r.ingredients || []).forEach(function (ing) {
            var line = escapeHtml(ing.name);
            if (ing.amount) line += ' — ' + ing.amount;
            if (ing.unit)   line += ' ' + escapeHtml(ing.unit);
            html += '<li>' + line + '</li>';
        });
        html += '</ul></div>';

        // Instructions
        html += '<div class="detail-section"><h3>Instructions</h3>' +
                '<div class="detail-instructions">' + escapeHtml(r.instructions) + '</div></div>';

        // Owner & dates
        html += '<div class="detail-section" style="font-size:.82rem;color:var(--text-muted);">' +
                'Created by <strong>' + escapeHtml(r.ownerUsername) + '</strong> on ' + formatDate(r.createdAt);
        if (r.updatedAt && r.updatedAt !== r.createdAt) {
            html += ' · Updated ' + formatDate(r.updatedAt);
        }
        html += '</div>';

        // Actions (owner only)
        if (r.editable) {
            html += '<div class="detail-actions">' +
                    '  <button class="btn btn-primary btn-sm" id="btn-edit-recipe">✏️ Edit</button>' +
                    '  <button class="btn btn-danger btn-sm" id="btn-delete-recipe">🗑️ Delete</button>' +
                    '</div>';

            // Image upload
            html += '<div class="image-upload-area">' +
                    '  <label for="image-input">📷 Click to upload image (max 5 MB)</label>' +
                    '  <input type="file" id="image-input" accept="image/*">' +
                    '</div>';
        }

        $('#detail-body').html(html);
    }

    // Close detail
    $('#detail-close').on('click', function () { $('#detail-modal').hide(); });
    $('#detail-modal').on('click', function (e) {
        if ($(e.target).hasClass('modal-overlay')) $('#detail-modal').hide();
    });

    // Edit from detail
    $(document).on('click', '#btn-edit-recipe', function () {
        $('#detail-modal').hide();
        openRecipeModal(currentRecipe);
    });

    // Delete
    $(document).on('click', '#btn-delete-recipe', function () {
        if (!currentRecipe) return;
        if (!confirm('Delete "' + currentRecipe.name + '"? This cannot be undone.')) return;

        $.ajax({
            url: API + '/recipes/' + currentRecipe.id,
            method: 'DELETE'
        }).done(function () {
            toast('Recipe deleted', 'success');
            $('#detail-modal').hide();
            loadRecipes();
        }).fail(function (xhr) {
            var msg = (xhr.responseJSON && xhr.responseJSON.message) || 'Delete failed';
            toast(msg, 'error');
        });
    });

    // Image upload
    $(document).on('change', '#image-input', function () {
        if (!currentRecipe) return;
        var file = this.files[0];
        if (!file) return;

        if (file.size > 5 * 1024 * 1024) {
            toast('Image must be under 5 MB', 'error');
            return;
        }

        var formData = new FormData();
        formData.append('file', file);

        $.ajax({
            url: API + '/recipes/' + currentRecipe.id + '/image',
            method: 'POST',
            data: formData,
            processData: false,
            contentType: false
        }).done(function (r) {
            toast('Image uploaded!', 'success');
            currentRecipe = r;
            renderDetail(r);
            loadRecipes();    // refresh cards
        }).fail(function (xhr) {
            var msg = (xhr.responseJSON && xhr.responseJSON.message) || 'Upload failed';
            toast(msg, 'error');
        });
    });

});
