package com.alfadesk.artdroid.apps;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Button;
import android.widget.GridLayout;
import android.widget.TextView;

import com.alfadesk.artdroid.R;

public class CalculatorView {

    public static View create(Context context) {
        View root = LayoutInflater.from(context).inflate(R.layout.view_calculator, null, false);
        TextView tvExpr = root.findViewById(R.id.tvCalcExpression);
        TextView tvDisplay = root.findViewById(R.id.tvCalcDisplay);
        GridLayout grid = root.findViewById(R.id.calcGrid);

        final StringBuilder current = new StringBuilder();
        final String[] keys = {
                "C", "⌫", "%", "/",
                "7", "8", "9", "*",
                "4", "5", "6", "-",
                "1", "2", "3", "+",
                "±", "0", ".", "="
        };

        for (String key : keys) {
            Button btn = new Button(context);
            btn.setText(key);
            btn.setTextSize(16f);
            btn.setAllCaps(false);
            boolean isEq = "=".equals(key);
            btn.setBackgroundResource(isEq ? R.drawable.bg_button_primary : R.drawable.bg_button_subtle);
            btn.setTextColor(isEq ? 0xFFFFFFFF : context.getResources().getColor(R.color.art_text_primary));

            GridLayout.LayoutParams lp = new GridLayout.LayoutParams();
            lp.width = 0;
            lp.height = 0;
            lp.columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f);
            lp.rowSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f);
            lp.setMargins(4, 4, 4, 4);
            btn.setLayoutParams(lp);

            btn.setOnClickListener(v -> {
                if ("C".equals(key)) {
                    current.setLength(0);
                    tvExpr.setText("");
                    tvDisplay.setText("0");
                } else if ("⌫".equals(key)) {
                    if (current.length() > 0) {
                        current.deleteCharAt(current.length() - 1);
                    }
                    tvDisplay.setText(current.length() == 0 ? "0" : current.toString());
                } else if ("±".equals(key)) {
                    if (current.length() > 0 && current.charAt(0) == '-') {
                        current.deleteCharAt(0);
                    } else if (current.length() > 0) {
                        current.insert(0, '-');
                    }
                    tvDisplay.setText(current.length() == 0 ? "0" : current.toString());
                } else if ("=".equals(key)) {
                    String expr = current.toString();
                    if (expr.isEmpty()) return;
                    tvExpr.setText(expr + " =");
                    try {
                        double res = evaluateExpression(expr);
                        String formatted = formatResult(res);
                        current.setLength(0);
                        current.append(formatted);
                        tvDisplay.setText(formatted);
                    } catch (Exception e) {
                        tvDisplay.setText("Error");
                        current.setLength(0);
                    }
                } else {
                    current.append(key);
                    tvDisplay.setText(current.toString());
                }
            });

            grid.addView(btn);
        }

        return root;
    }

    public static String formatResult(double v) {
        if (Double.isNaN(v) || Double.isInfinite(v)) return "Error";
        if (Math.abs(v - Math.rint(v)) < 1e-10) {
            return String.valueOf((long) Math.rint(v));
        }
        return String.valueOf(v);
    }

    public static double evaluateExpression(String str) {
        return new Object() {
            int pos = -1, ch;

            void nextChar() {
                ch = (++pos < str.length()) ? str.charAt(pos) : -1;
            }

            boolean eat(int charToEat) {
                while (ch == ' ') nextChar();
                if (ch == charToEat) {
                    nextChar();
                    return true;
                }
                return false;
            }

            double parse() {
                nextChar();
                double x = parseExpression();
                if (pos < str.length()) throw new RuntimeException("Unexpected: " + (char) ch);
                return x;
            }

            double parseExpression() {
                double x = parseTerm();
                for (;;) {
                    if (eat('+')) x += parseTerm();
                    else if (eat('-')) x -= parseTerm();
                    else return x;
                }
            }

            double parseTerm() {
                double x = parseFactor();
                for (;;) {
                    if (eat('*')) x *= parseFactor();
                    else if (eat('/')) {
                        double d = parseFactor();
                        if (d == 0) throw new ArithmeticException("Divide by zero");
                        x /= d;
                    } else if (eat('%')) {
                        x %= parseFactor();
                    } else return x;
                }
            }

            double parseFactor() {
                if (eat('+')) return parseFactor();
                if (eat('-')) return -parseFactor();
                double x;
                int startPos = this.pos;
                if (eat('(')) {
                    x = parseExpression();
                    eat(')');
                } else if ((ch >= '0' && ch <= '9') || ch == '.') {
                    while ((ch >= '0' && ch <= '9') || ch == '.') nextChar();
                    x = Double.parseDouble(str.substring(startPos, this.pos));
                } else {
                    throw new RuntimeException("Unexpected: " + (char) ch);
                }
                return x;
            }
        }.parse();
    }
}
