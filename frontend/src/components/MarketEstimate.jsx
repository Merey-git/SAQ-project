const money = (amount) => new Intl.NumberFormat('ru-KZ').format(amount) + ' ₸';

export default function MarketEstimate({ market }) {
  if (!market) return null;
  const labels = {
    BELOW_REFERENCE: 'Цена ниже исторического диапазона',
    ABOVE_REFERENCE: 'Цена выше исторического диапазона',
    WITHIN_REFERENCE: 'Цена внутри исторического диапазона',
    PRICE_REQUIRED: 'Укажите цену для сравнения'
  };
  return (
    <section className="ai-assessment" aria-label="Сравнение с данными Kolesa.kz">
      <h3>Сравнение цен · Kolesa.kz, {market.snapshotYear}</h3>
      {market.status !== 'INSUFFICIENT_DATA' && <>
        <p><strong>{labels[market.status]}</strong></p>
        <p>{market.vehicle}, {market.year} г. Ориентир: <strong>{money(market.medianKzt)}</strong>.</p>
        <p>Диапазон 10–90 перцентилей: {money(market.lowerKzt)} — {money(market.upperKzt)}.</p>
        <p className="muted small">Сравнение с {market.samples} объявлениями, годы выпуска {market.minYear}–{market.maxYear}.
          Это цены предложений из старого снимка, не оценка вероятности мошенничества.</p>
      </>}
      <p className="muted small">{market.limitation}</p>
      <a href={market.source} target="_blank" rel="noreferrer">Источник данных</a>
    </section>
  );
}
