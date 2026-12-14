import { render, screen } from '@testing-library/react';
import AiAssessment from './AiAssessment.jsx';

it('puts borderline scores in context on either side of the threshold', () => {
  const card = score => <AiAssessment assessment={{ model: { score, contributions: [] }, nextSteps: [] }} />;
  const { rerender } = render(card(44));
  expect(screen.getByText('Неоднозначная оценка')).toBeVisible();
  rerender(card(55));
  expect(screen.getByText('Неоднозначная оценка')).toBeVisible();
  expect(screen.getByText('55 / 100').closest('details')).not.toHaveAttribute('open');
});

it('explains the additional classifier when the primary model abstains', () => {
  render(<AiAssessment assessment={{ model: { score: null, contributions: [] }, nextSteps: [], subwordAlert: true }} />);
  expect(screen.getByRole('status')).toHaveTextContent('Дополнительная модель');
  expect(screen.queryByText(/0 \/ 100/)).not.toBeInTheDocument();
});

it('prioritizes a code request even when the learned score is low', () => {
  render(<AiAssessment assessment={{
    model: { score: 41, contributions: [] }, nextSteps: [],
    warning: { weight: 90, reason: 'Не передавайте CVV' }
  }} />);
  expect(screen.getByRole('alert')).toHaveTextContent('Не передавайте CVV');
  expect(screen.getByText(/41 \/ 100/).closest('details')).not.toHaveAttribute('open');
});

it('shows abstention without a misleading zero score', () => {
  render(<AiAssessment assessment={{
    model: { score: null, contributions: [] }, disagreement: false,
    limitation: 'Учебная модель', nextSteps: ['Проверьте документы']
  }} />);
  expect(screen.getByText(/Недостаточно данных/)).toBeInTheDocument();
  expect(screen.queryByText(/0 \/ 100/)).not.toBeInTheDocument();
  expect(screen.getByText('Проверьте документы')).toBeInTheDocument();
});

it('shows model disagreement and experimental limitations', () => {
  render(<AiAssessment assessment={{
    model: { score: 72.3, contributions: [{ term: 'аванс', value: 0.2 }],
      vocabularyCoverage: 0.8, trainCount: 50, testCount: 12, modelVersion: 'test' },
    disagreement: true, limitation: 'Синтетические учебные данные', nextSteps: []
  }} />);
  expect(screen.getByText('72 / 100')).toBeInTheDocument();
  expect(screen.getByRole('status')).toHaveTextContent('отличается');
  expect(screen.getByText('Синтетические учебные данные')).toBeInTheDocument();
});
