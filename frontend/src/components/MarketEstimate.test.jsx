import { render, screen } from '@testing-library/react';
import MarketEstimate from './MarketEstimate.jsx';

it('labels the old price snapshot and does not call a low price fraud', () => {
  render(<MarketEstimate market={{status:'BELOW_REFERENCE', snapshotYear:2025, vehicle:'Toyota Camry',
    year:2018, minYear:2016, maxYear:2020, samples:42, medianKzt:12270000, lowerKzt:9000000, upperKzt:14500000,
    limitation:'Низкая цена не доказывает мошенничество.', source:'https://www.kaggle.com/'}} />);
  expect(screen.getByText('Цена ниже исторического диапазона')).toBeInTheDocument();
  expect(screen.getByText(/Низкая цена не доказывает/)).toBeInTheDocument();
  expect(screen.getByRole('heading')).toHaveTextContent('2025');
});

it('shows unavailable comparisons without rendering invented prices', () => {
  render(<MarketEstimate market={{status:'INSUFFICIENT_DATA', snapshotYear:2025,
    limitation:'Недостаточно автомобилей', source:'https://www.kaggle.com/'}} />);
  expect(screen.getByText('Недостаточно автомобилей')).toBeInTheDocument();
  expect(screen.queryByText(/Ориентир:/)).not.toBeInTheDocument();
});
