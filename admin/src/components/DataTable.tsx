import type { ReactNode } from "react";

export interface DataColumn<T> {
  key: string;
  header: string;
  render: (row: T) => ReactNode;
  align?: "start" | "center" | "end";
}

export function DataTable<T>({
  columns,
  rows,
  getRowKey,
  emptyMessage,
}: {
  columns: Array<DataColumn<T>>;
  rows: T[];
  getRowKey: (row: T) => string;
  emptyMessage: string;
}) {
  return <div className="table-scroll"><table className="data-table">
    <thead><tr>{columns.map((column) => <th scope="col" key={column.key} style={{ textAlign: column.align ?? "start" }}>{column.header}</th>)}</tr></thead>
    <tbody>{rows.length ? rows.map((row) => <tr key={getRowKey(row)}>{columns.map((column) => <td key={column.key} style={{ textAlign: column.align ?? "start" }}>{column.render(row)}</td>)}</tr>) : <tr><td className="data-table__empty" colSpan={columns.length}>{emptyMessage}</td></tr>}</tbody>
  </table></div>;
}
