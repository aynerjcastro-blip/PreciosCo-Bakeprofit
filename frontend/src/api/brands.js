import { API_ORIGIN, getJson } from './http';

export function findBrands({ sectionId, categoryId, signal }) {
    const query = new URLSearchParams({ sectionId });
    if (categoryId != null) query.set('categoryId', categoryId);
    return getJson(`${API_ORIGIN}/api/brands?${query}`, { signal });
}
