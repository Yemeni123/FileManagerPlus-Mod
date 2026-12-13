"""Reuse the host's own file-name filtering path. Reject unknown layouts."""
import re

def install(root, check=False):
    src=root/'smali/ax/g7/a0.smali'
    model=src.with_name('d1.smali')
    dest=src.with_name('ShelfSearch.smali')
    if not src.exists() or not model.exists() or dest.exists():
        raise ValueError('Unrecognized explorer search adapter')
    data=src.read_text()
    spec=r'(?ms)^\.method public M7\(Ljava/util/List;\)Ljava/util/List;.*?^\.end method'
    original,=re.findall(spec,data)
    filt,=re.findall(spec,model.read_text())
    hook='    invoke-virtual {v0, v1}, Landroid/widget/TextView;->setOnEditorActionListener(Landroid/widget/TextView$OnEditorActionListener;)V'
    field='.field public f2:Landroid/widget/EditText;'
    if not (data.count(hook)==data.count(field)==1 and 'return-object p1' in original
            and '.locals 0' in original and 'Lax/f7/x;->w()Ljava/lang/String;' in filt
            and 'Lax/g7/a0;->M7(' in data.split('.method public c7()V')[-1].split('.end method')[0]
            and 'Lax/g7/a0;->f2:Landroid/widget/EditText;' in data.split(hook)[0][-300:]):
        raise ValueError('Incompatible explorer filter')
    filt=filt.replace('Lax/g7/d1;->E3:', 'Lax/g7/a0;->shelfQuery:')
    if 'Lax/g7/d1;' in filt or filt.count('->shelfQuery:')!=2:
        raise ValueError('Unexpected filter dependencies')
    if check:
        return
    data=data.replace(original,filt).replace(field,field+'\n.field public shelfQuery:Ljava/lang/String;')
    src.write_text(data.replace(hook,hook+"""
    new-instance v1, Lax/g7/ShelfSearch;
    invoke-direct {v1, p0}, Lax/g7/ShelfSearch;-><init>(Lax/g7/a0;)V
    invoke-virtual {v0, v1}, Landroid/widget/TextView;->addTextChangedListener(Landroid/text/TextWatcher;)V
"""))
    dest.write_text(""".class public final Lax/g7/ShelfSearch;
.super Ljava/lang/Object;
.implements Landroid/text/TextWatcher;
.field private final owner:Lax/g7/a0;

.method public constructor <init>(Lax/g7/a0;)V
    .locals 0
    invoke-direct {p0}, Ljava/lang/Object;-><init>()V
    iput-object p1, p0, Lax/g7/ShelfSearch;->owner:Lax/g7/a0;
    return-void
.end method

.method public afterTextChanged(Landroid/text/Editable;)V
    .locals 2
    iget-object v0, p0, Lax/g7/ShelfSearch;->owner:Lax/g7/a0;
    iget-object v1, v0, Lax/g7/a0;->f2:Landroid/widget/EditText;
    if-eqz v1, :done
    invoke-virtual {v1}, Landroid/widget/EditText;->getText()Landroid/text/Editable;
    move-result-object v1
    if-ne v1, p1, :done
    invoke-virtual {p1}, Ljava/lang/Object;->toString()Ljava/lang/String;
    move-result-object p1
    iget-object v1, v0, Lax/g7/a0;->shelfQuery:Ljava/lang/String;
    invoke-virtual {p1, v1}, Ljava/lang/String;->equals(Ljava/lang/Object;)Z
    move-result v1
    if-nez v1, :done
    iput-object p1, v0, Lax/g7/a0;->shelfQuery:Ljava/lang/String;
    invoke-virtual {v0}, Lax/g7/a0;->c7()V
    :done
    return-void
.end method

.method public beforeTextChanged(Ljava/lang/CharSequence;III)V
    .locals 0
    return-void
.end method

.method public onTextChanged(Ljava/lang/CharSequence;III)V
    .locals 0
    return-void
.end method
""")
