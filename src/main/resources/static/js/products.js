'use strict';

const byId = id => document.getElementById(id);
const rows = byId('productRows');
const feedback = byId('feedback');
const dialog = byId('productDialog');
const form = byId('productForm');
const csrfHeader = document.querySelector('meta[name="csrf-header"]').content;
const csrfToken = document.querySelector('meta[name="csrf-token"]').content;
const priceFormat = new Intl.NumberFormat('en-US', { minimumFractionDigits: 2, maximumFractionDigits: 2 });
let page = 0;
let totalPages = 0;
let activeSearch = '';
let requestNumber = 0;
let busy = false;

function message(element, text, success = false) {
    element.hidden = false;
    element.classList.toggle('success', success);
    element.textContent = text;
}

async function api(path, options = {}) {
    const response = await fetch(path, {
        credentials: 'same-origin',
        ...options,
        headers: { 'Accept': 'application/json', [csrfHeader]: csrfToken, ...(options.headers || {}) }
    });
    if (response.status === 401) {
        location.assign('/login');
        throw new Error('Your session has expired. Please sign in.');
    }
    if (response.status === 204) return null;
    const data = await response.json().catch(() => ({}));
    if (!response.ok) {
        const details = Object.entries(data.errors || {}).map(([field, error]) => field + ': ' + error);
        throw new Error([data.message || 'Request failed (' + response.status + ')', ...details].join('\n'));
    }
    return data;
}

function textCell(value, className) {
    const cell = document.createElement('td');
    if (className) cell.className = className;
    cell.textContent = value;
    return cell;
}

function button(label, style, listener) {
    const element = document.createElement('button');
    element.type = 'button';
    element.textContent = label;
    element.className = style;
    element.addEventListener('click', listener);
    return element;
}

function render(data) {
    rows.replaceChildren();
    totalPages = data.totalPages;
    byId('total').textContent = data.totalElements + (data.totalElements === 1 ? ' product' : ' products');
    byId('pageLabel').textContent = totalPages ? 'Page ' + (data.page + 1) + ' of ' + totalPages : 'No results';
    byId('previous').disabled = page <= 0;
    byId('next').disabled = page + 1 >= totalPages;
    if (!data.content.length) {
        const row = document.createElement('tr');
        const cell = textCell(activeSearch ? 'No products match your filters.' : 'No products yet. Add a product to get started.', 'empty');
        cell.colSpan = 5;
        row.append(cell);
        rows.append(row);
        return;
    }
    for (const product of data.content) {
        const row = document.createElement('tr');
        const name = document.createElement('td');
        name.className = 'name-cell';
        const title = document.createElement('strong');
        title.textContent = product.name;
        const description = document.createElement('span');
        description.textContent = product.description || '—';
        description.title = product.description || '';
        name.append(title, description);
        const actions = document.createElement('td');
        const actionGroup = document.createElement('div');
        actionGroup.className = 'action-cell';
        actionGroup.append(button('Edit', 'secondary', () => openEditor(product)),
            button('Delete', 'danger', () => removeProduct(product)));
        actions.append(actionGroup);
        row.append(textCell(product.id), name, textCell(priceFormat.format(product.price), 'price'),
            textCell(new Date(product.createdAt).toLocaleDateString()), actions);
        rows.append(row);
    }
}

async function loadProducts() {
    const request = ++requestNumber;
    byId('loading').textContent = 'Loading…';
    byId('previous').disabled = true;
    byId('next').disabled = true;
    try {
        const params = new URLSearchParams(activeSearch);
        params.set('page', page);
        params.set('size', 10);
        const data = await api('/api/products?' + params);
        if (request !== requestNumber) return;
        if (page > 0 && data.content.length === 0) {
            page = Math.max(0, data.totalPages - 1);
            return loadProducts();
        }
        render(data);
    } catch (error) {
        if (request === requestNumber) message(feedback, error.message);
    } finally {
        if (request === requestNumber) byId('loading').textContent = '';
    }
}

byId('filterForm').addEventListener('submit', event => {
    event.preventDefault();
    const params = new URLSearchParams();
    for (const [key, value] of new FormData(event.currentTarget)) {
        if (value.trim()) params.set(key, value.trim());
    }
    if (params.has('minPrice') && params.has('maxPrice') && Number(params.get('minPrice')) > Number(params.get('maxPrice'))) {
        message(feedback, 'Minimum price must not exceed maximum price.');
        return;
    }
    feedback.hidden = true;
    activeSearch = params.toString();
    page = 0;
    loadProducts();
});
byId('reset').addEventListener('click', () => {
    byId('filterForm').reset();
    feedback.hidden = true;
    activeSearch = '';
    page = 0;
    loadProducts();
});
byId('previous').addEventListener('click', () => { if (page > 0) { page--; loadProducts(); } });
byId('next').addEventListener('click', () => { if (page + 1 < totalPages) { page++; loadProducts(); } });

function openEditor(product = null) {
    form.reset();
    byId('formFeedback').hidden = true;
    byId('dialogTitle').textContent = product ? 'Edit product' : 'Add product';
    byId('productId').value = product?.id || '';
    byId('productName').value = product?.name || '';
    byId('productDescription').value = product?.description || '';
    byId('productPrice').value = product?.price ?? '';
    dialog.showModal();
}
byId('add').addEventListener('click', () => openEditor());
byId('cancel').addEventListener('click', () => dialog.close());
byId('closeDialog').addEventListener('click', () => dialog.close());

form.addEventListener('submit', async event => {
    event.preventDefault();
    if (busy) return;
    busy = true;
    const submit = form.querySelector('button[type="submit"]');
    submit.disabled = true;
    byId('formFeedback').hidden = true;
    try {
        const id = byId('productId').value;
        const payload = {
            name: byId('productName').value.trim(),
            description: byId('productDescription').value.trim(),
            price: byId('productPrice').value
        };
        await api('/api/products' + (id ? '/' + id : ''), {
            method: id ? 'PUT' : 'POST',
            headers: {'Content-Type': 'application/json'},
            body: JSON.stringify(payload)
        });
        dialog.close();
        message(feedback, id ? 'Product updated.' : 'Product created.', true);
        if (!id) page = 0;
        await loadProducts();
    } catch (error) {
        message(byId('formFeedback'), error.message);
    } finally {
        submit.disabled = false;
        busy = false;
    }
});

async function removeProduct(product) {
    if (busy || !confirm('Delete "' + product.name + '"? This cannot be undone.')) return;
    busy = true;
    try {
        await api('/api/products/' + product.id, {method: 'DELETE'});
        message(feedback, 'Product deleted.', true);
        await loadProducts();
    } catch (error) {
        message(feedback, error.message);
    } finally {
        busy = false;
    }
}

byId('logout').addEventListener('click', async () => {
    try {
        await api('/api/auth/logout', {method: 'POST'});
        location.assign('/login');
    } catch (error) {
        message(feedback, error.message);
    }
});
loadProducts();
