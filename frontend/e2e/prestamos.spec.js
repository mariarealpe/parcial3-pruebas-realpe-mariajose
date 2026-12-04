import { test, expect } from '@playwright/test'
import { devolverPrestamosDe, prestarPorApi } from './apoyo.js'

// Limpieza: después de cada prueba se devuelven los préstamos que se crearon
test.afterEach(async ({ request }) => {
    await devolverPrestamosDe(request, 'Daniela Ospina')
    await devolverPrestamosDe(request, 'Juan Felipe Cárdenas')
    await devolverPrestamosDe(request, 'Santiago Morales')
})


test('prestar un libro desde el formulario', async ({ page }) => {
    await page.goto('/')
    await page.getByLabel('Estudiante', { exact: true }).selectOption({ label: 'Daniela Ospina' })
    await page.getByLabel('Libro', { exact: true }).selectOption({ label: 'El túnel' })
    await page.getByLabel('Fecha del préstamo').fill('2026-12-01')
    await page.getByRole('button', { name: 'Prestar' }).click()

    await expect(page.getByRole('status')).toHaveText(
        'Préstamo registrado: El túnel para Daniela Ospina. Fecha límite: 2026-12-08'
    )
    await expect(page.getByTestId('prestamos-activos')).toContainText('Daniela Ospina')
})


test('muestra error al pedir un cuarto préstamo', async ({ page, request }) => {
    await prestarPorApi(request, 'Juan Felipe Cárdenas', 'Cien años de soledad', '2026-12-01')
    await prestarPorApi(request, 'Juan Felipe Cárdenas', 'Clean Code', '2026-12-01')
    await prestarPorApi(request, 'Juan Felipe Cárdenas', 'Ingeniería de software', '2026-12-01')

    await page.goto('/')
    await page.getByLabel('Estudiante', { exact: true }).selectOption({ label: 'Juan Felipe Cárdenas' })
    await page.getByLabel('Libro', { exact: true }).selectOption({ label: 'El túnel' })
    await page.getByLabel('Fecha del préstamo').fill('2026-12-01')
    await page.getByRole('button', { name: 'Prestar' }).click()

    await expect(page.getByRole('alert')).toHaveText('El estudiante ya tiene 3 préstamos activos')
})

// 3.3 Devolver con multa
test('devolver un préstamo con 3 días de retraso', async ({ page, request }) => {
    await prestarPorApi(request, 'Santiago Morales', 'Clean Code', '2026-12-01')

    await page.goto('/')
    await page.getByLabel('Fecha de devolución').fill('2026-12-11')
    const boton = page.getByRole('button', { name: 'Devolver Clean Code de Santiago Morales' })
    await boton.click()

    await expect(page.getByRole('status')).toHaveText('Devolución registrada: Clean Code. Multa: $3.000')
    await expect(boton).toHaveCount(0)
})

// 3.4 Caso libre: un libro sin ejemplares muestra el error de la API
test('no presta un libro sin ejemplares', async ({ page }) => {
    await page.goto('/')
    await page.getByLabel('Estudiante', { exact: true }).selectOption({ label: 'Daniela Ospina' })
    await page.getByLabel('Libro', { exact: true }).selectOption({ label: 'Estructuras de datos en Java' })
    await page.getByLabel('Fecha del préstamo').fill('2026-12-01')
    await page.getByRole('button', { name: 'Prestar' }).click()

    await expect(page.getByRole('alert')).toHaveText('El libro no tiene ejemplares disponibles')
})