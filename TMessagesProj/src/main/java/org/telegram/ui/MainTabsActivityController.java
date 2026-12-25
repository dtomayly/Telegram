package org.telegram.ui;

import android.view.View;

public interface MainTabsActivityController {
    void setTabsVisible(boolean visible);
    void openAccountSelector(View anchor);
    void switchAccount(boolean next);
}
